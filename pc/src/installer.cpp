// Teaching Studio installer: installs to %LOCALAPPDATA%\Programs\TeachingStudio,
// creates Desktop + Start Menu shortcuts, registers an uninstaller. No admin needed.
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <shlobj.h>
#include <shellapi.h>
#include <shobjidl.h>
#include <objbase.h>
#include <string>
#include <vector>

#define IDR_PAYLOAD 201
static const wchar_t* VERSION = L"3.8";

static std::wstring KnownFolder(int csidl) {
    wchar_t buf[MAX_PATH] = {0};
    if (SUCCEEDED(SHGetFolderPathW(nullptr, csidl, nullptr, 0, buf))) return buf;
    return L"";
}
static bool EnsureDir(const std::wstring& p) {
    if (p.empty()) return false;
    size_t pos = 0;
    while (true) {
        pos = p.find(L'\\', pos + 1);
        std::wstring part = (pos == std::wstring::npos) ? p : p.substr(0, pos);
        if (part.size() > 2) CreateDirectoryW(part.c_str(), nullptr);
        if (pos == std::wstring::npos) break;
    }
    return GetFileAttributesW(p.c_str()) != INVALID_FILE_ATTRIBUTES;
}
static bool WriteFileBytes(const std::wstring& path, const void* data, DWORD size) {
    HANDLE h = CreateFileW(path.c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS,
                           FILE_ATTRIBUTE_NORMAL, nullptr);
    if (h == INVALID_HANDLE_VALUE) return false;
    DWORD written = 0;
    BOOL ok = WriteFile(h, data, size, &written, nullptr);
    CloseHandle(h);
    return ok && written == size;
}
static bool ExtractPayload(const std::wstring& dest) {
    HRSRC r = FindResourceW(nullptr, MAKEINTRESOURCEW(IDR_PAYLOAD), RT_RCDATA);
    if (!r) return false;
    HGLOBAL g = LoadResource(nullptr, r);
    DWORD size = SizeofResource(nullptr, r);
    const void* data = LockResource(g);
    if (!data || !size) return false;
    return WriteFileBytes(dest, data, size);
}
static bool CopySelf(const std::wstring& dest) {
    wchar_t self[MAX_PATH] = {0};
    GetModuleFileNameW(nullptr, self, MAX_PATH);
    if (_wcsicmp(self, dest.c_str()) == 0) return true;
    return CopyFileW(self, dest.c_str(), FALSE) != 0;
}
static bool MakeShortcut(const std::wstring& lnkPath, const std::wstring& target,
                         const std::wstring& workDir) {
    IShellLinkW* link = nullptr;
    HRESULT hr = CoCreateInstance(CLSID_ShellLink, nullptr, CLSCTX_INPROC_SERVER,
                                  IID_IShellLinkW, (void**)&link);
    if (FAILED(hr) || !link) return false;
    link->SetPath(target.c_str());
    link->SetWorkingDirectory(workDir.c_str());
    link->SetDescription(L"Teaching Studio - Next-Gen Scholars Academy");
    link->SetIconLocation(target.c_str(), 0);
    IPersistFile* pf = nullptr;
    hr = link->QueryInterface(IID_IPersistFile, (void**)&pf);
    bool ok = false;
    if (SUCCEEDED(hr) && pf) { ok = SUCCEEDED(pf->Save(lnkPath.c_str(), TRUE)); pf->Release(); }
    link->Release();
    return ok;
}
static void RegSet(HKEY key, const wchar_t* name, const std::wstring& val) {
    RegSetValueExW(key, name, 0, REG_SZ, (const BYTE*)val.c_str(),
                   (DWORD)((val.size() + 1) * sizeof(wchar_t)));
}
static void RegisterUninstall(const std::wstring& dir, const std::wstring& exe) {
    HKEY key = nullptr;
    if (RegCreateKeyExW(HKEY_CURRENT_USER,
        L"Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\TeachingStudio",
        0, nullptr, 0, KEY_WRITE, nullptr, &key, nullptr) != ERROR_SUCCESS) return;
    RegSet(key, L"DisplayName", L"Teaching Studio");
    RegSet(key, L"DisplayVersion", VERSION);
    RegSet(key, L"Publisher", L"Next-Gen Scholars Academy");
    RegSet(key, L"InstallLocation", dir);
    RegSet(key, L"DisplayIcon", exe);
    RegSet(key, L"UninstallString", L"\"" + dir + L"\\Uninstall.exe\" /uninstall");
    DWORD sizeKB = 600, one = 1;
    RegSetValueExW(key, L"EstimatedSize", 0, REG_DWORD, (const BYTE*)&sizeKB, 4);
    RegSetValueExW(key, L"NoModify", 0, REG_DWORD, (const BYTE*)&one, 4);
    RegSetValueExW(key, L"NoRepair", 0, REG_DWORD, (const BYTE*)&one, 4);
    RegCloseKey(key);
}
static std::wstring InstallDir() {
    return KnownFolder(CSIDL_LOCAL_APPDATA) + L"\\Programs\\TeachingStudio";
}
static int DoUninstall(bool silent) {
    std::wstring dir = InstallDir();
    if (!silent && MessageBoxW(nullptr,
        L"Remove Teaching Studio from this PC?\n\nYour saved lessons inside the app will also be removed.",
        L"Teaching Studio", MB_YESNO | MB_ICONQUESTION) != IDYES) return 0;
    DeleteFileW((KnownFolder(CSIDL_DESKTOPDIRECTORY) + L"\\Teaching Studio.lnk").c_str());
    DeleteFileW((KnownFolder(CSIDL_PROGRAMS) + L"\\Teaching Studio.lnk").c_str());
    RegDeleteKeyW(HKEY_CURRENT_USER,
        L"Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\TeachingStudio");
    DeleteFileW((dir + L"\\Teaching-Studio.exe").c_str());
    // remove app data + install folder, then self-delete via cmd after exit
    std::wstring data = KnownFolder(CSIDL_LOCAL_APPDATA) + L"\\TeachingStudio";
    std::wstring cmd = L"/c timeout /t 1 /nobreak >nul & rmdir /s /q \"" + dir +
                       L"\" & rmdir /s /q \"" + data + L"\"";
    ShellExecuteW(nullptr, L"open", L"cmd.exe", cmd.c_str(), nullptr, SW_HIDE);
    if (!silent) MessageBoxW(nullptr, L"Teaching Studio has been removed.",
                             L"Teaching Studio", MB_OK | MB_ICONINFORMATION);
    return 0;
}
int WINAPI wWinMain(HINSTANCE, HINSTANCE, LPWSTR cmdLine, int) {
    CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);
    std::wstring args = cmdLine ? cmdLine : L"";
    bool silent = args.find(L"/S") != std::wstring::npos ||
                  args.find(L"/silent") != std::wstring::npos;
    if (args.find(L"/uninstall") != std::wstring::npos) return DoUninstall(silent);

    std::wstring dir = InstallDir();
    std::wstring exe = dir + L"\\Teaching-Studio.exe";
    if (!silent && MessageBoxW(nullptr,
        L"Install Teaching Studio v3.8?\n\n"
        L"It will be installed for your account (no administrator needed), "
        L"with a Desktop icon and a Start Menu shortcut.\n\n"
        L"Natural ink: writing follows your exact hand, with an Ink slider "
        L"if you ever want it smoother.",
        L"Teaching Studio Setup", MB_OKCANCEL | MB_ICONINFORMATION) != IDOK) return 0;

    if (!EnsureDir(dir) || !ExtractPayload(exe)) {
        if (!silent) MessageBoxW(nullptr,
            L"Installation could not finish.\n\nIf Teaching Studio is open, "
            L"close it and run this installer again.",
            L"Teaching Studio Setup", MB_OK | MB_ICONERROR);
        return 1;
    }
    CopySelf(dir + L"\\Uninstall.exe");
    bool desk = MakeShortcut(KnownFolder(CSIDL_DESKTOPDIRECTORY) + L"\\Teaching Studio.lnk", exe, dir);
    bool start = MakeShortcut(KnownFolder(CSIDL_PROGRAMS) + L"\\Teaching Studio.lnk", exe, dir);
    RegisterUninstall(dir, exe);

    if (!silent) {
        std::wstring msg = L"Teaching Studio v3.8 is installed.\n\n";
        msg += desk ? L"Desktop icon: created.\n" : L"Desktop icon: could not be created.\n";
        msg += start ? L"Start Menu shortcut: created.\n\n" : L"Start Menu shortcut: could not be created.\n\n";
        msg += L"Open Teaching Studio now?";
        if (MessageBoxW(nullptr, msg.c_str(), L"Teaching Studio Setup",
                        MB_YESNO | MB_ICONINFORMATION) == IDYES)
            ShellExecuteW(nullptr, L"open", exe.c_str(), nullptr, dir.c_str(), SW_SHOWNORMAL);
    }
    return 0;
}
