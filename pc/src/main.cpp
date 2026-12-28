// Teaching Studio — standalone Windows app (no browser needed).
// Native window hosting the teaching board in WebView2 (built into Windows 10/11).
// Auto-update: (1) lesson content updates itself from the pc/version.json feed inside
// the page; (2) this shell checks pc/exe-version.json and can download, verify
// (SHA-256) and install a newer Teaching-Studio.exe, then relaunch.
#define WIN32_LEAN_AND_MEAN
#define NOMINMAX
#include <windows.h>
#include <winhttp.h>
#include <shlobj.h>
#include <shellapi.h>
#include <bcrypt.h>
#include <string>
#include <vector>
#include <functional>
#include <atomic>
#include "WebView2.h"

static const wchar_t* APP_VERSION = L"3.9";
static const wchar_t* EXE_FEED =
    L"https://raw.githubusercontent.com/Thetechfluencer/teaching-studio-android/main/pc/exe-version.json";
#define WM_UPDATE_READY (WM_APP + 1)
#define IDR_HTML 101
#define IDR_LOADER 102

static HWND g_hwnd = nullptr;
static ICoreWebView2Controller* g_controller = nullptr;
static ICoreWebView2* g_webview = nullptr;
static std::wstring g_baseDir;      // %LOCALAPPDATA%\TeachingStudio
static std::wstring g_updateExe;    // downloaded newer exe
static std::wstring g_updateVer;

// ---------- helpers ----------
static std::wstring LocalAppData() {
    wchar_t buf[MAX_PATH] = {};
    SHGetFolderPathW(nullptr, CSIDL_LOCAL_APPDATA, nullptr, 0, buf);
    return buf;
}
static bool EnsureDir(const std::wstring& p) {
    return CreateDirectoryW(p.c_str(), nullptr) || GetLastError() == ERROR_ALREADY_EXISTS;
}
static bool WriteFileBytes(const std::wstring& path, const void* data, size_t len) {
    HANDLE h = CreateFileW(path.c_str(), GENERIC_WRITE, 0, nullptr, CREATE_ALWAYS,
                           FILE_ATTRIBUTE_NORMAL, nullptr);
    if (h == INVALID_HANDLE_VALUE) return false;
    DWORD written = 0;
    BOOL ok = WriteFile(h, data, (DWORD)len, &written, nullptr);
    CloseHandle(h);
    return ok && written == len;
}
static std::string ReadFileStr(const std::wstring& path) {
    HANDLE h = CreateFileW(path.c_str(), GENERIC_READ, FILE_SHARE_READ, nullptr,
                           OPEN_EXISTING, FILE_ATTRIBUTE_NORMAL, nullptr);
    if (h == INVALID_HANDLE_VALUE) return "";
    std::string out; char buf[8192]; DWORD n = 0;
    while (ReadFile(h, buf, sizeof(buf), &n, nullptr) && n) out.append(buf, n);
    CloseHandle(h);
    return out;
}
static bool ExtractResource(int id, const std::wstring& dest, bool onlyIfDiffSize) {
    HRSRC r = FindResourceW(nullptr, MAKEINTRESOURCEW(id), RT_RCDATA);
    if (!r) return false;
    HGLOBAL g = LoadResource(nullptr, r);
    DWORD size = SizeofResource(nullptr, r);
    void* data = LockResource(g);
    if (!data || !size) return false;
    if (onlyIfDiffSize) {
        WIN32_FILE_ATTRIBUTE_DATA fad{};
        if (GetFileAttributesExW(dest.c_str(), GetFileExInfoStandard, &fad) &&
            fad.nFileSizeLow == size && fad.nFileSizeHigh == 0)
            return true;
    }
    return WriteFileBytes(dest, data, size);
}
static int CmpVer(const std::wstring& a, const std::wstring& b) {
    auto parts = [](const std::wstring& s) {
        std::vector<int> v; std::wstring cur;
        for (wchar_t c : s + L".") {
            if (c == L'.') { v.push_back(cur.empty() ? 0 : _wtoi(cur.c_str())); cur.clear(); }
            else cur += c;
        }
        return v;
    };
    auto pa = parts(a), pb = parts(b);
    for (size_t i = 0; i < std::max(pa.size(), pb.size()); i++) {
        int d = (i < pa.size() ? pa[i] : 0) - (i < pb.size() ? pb[i] : 0);
        if (d) return d;
    }
    return 0;
}
static std::string Sha256Hex(const std::string& data) {
    BCRYPT_ALG_HANDLE alg = nullptr; BCRYPT_HASH_HANDLE hash = nullptr;
    std::string hex;
    if (BCryptOpenAlgorithmProvider(&alg, BCRYPT_SHA256_ALGORITHM, nullptr, 0) != 0) return hex;
    DWORD objLen = 0, got = 0;
    BCryptGetProperty(alg, BCRYPT_OBJECT_LENGTH, (PUCHAR)&objLen, sizeof(objLen), &got, 0);
    std::vector<unsigned char> obj(objLen);
    if (BCryptCreateHash(alg, &hash, obj.data(), objLen, nullptr, 0, 0) == 0) {
        BCryptHashData(hash, (PUCHAR)data.data(), (ULONG)data.size(), 0);
        unsigned char digest[32];
        if (BCryptFinishHash(hash, digest, sizeof(digest), 0) == 0) {
            const char* H = "0123456789abcdef";
            for (unsigned char b : digest) { hex += H[b >> 4]; hex += H[b & 15]; }
        }
        BCryptDestroyHash(hash);
    }
    BCryptCloseAlgorithmProvider(alg, 0);
    return hex;
}
// HTTPS GET (follows redirects). Returns body or empty on failure.
static std::string HttpGet(const std::wstring& url) {
    std::string out;
    URL_COMPONENTSW uc{}; uc.dwStructSize = sizeof(uc);
    wchar_t host[256] = {}, path[2048] = {};
    uc.lpszHostName = host; uc.dwHostNameLength = 256;
    uc.lpszUrlPath = path; uc.dwUrlPathLength = 2048;
    if (!WinHttpCrackUrl(url.c_str(), 0, 0, &uc)) return out;
    HINTERNET ses = WinHttpOpen(L"TeachingStudio/3.8", WINHTTP_ACCESS_TYPE_DEFAULT_PROXY,
                                WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0);
    if (!ses) return out;
    WinHttpSetTimeouts(ses, 8000, 8000, 15000, 30000);
    HINTERNET con = WinHttpConnect(ses, host, uc.nPort, 0);
    HINTERNET req = con ? WinHttpOpenRequest(con, L"GET", path, nullptr, WINHTTP_NO_REFERER,
                                             WINHTTP_DEFAULT_ACCEPT_TYPES,
                                             uc.nScheme == INTERNET_SCHEME_HTTPS ? WINHTTP_FLAG_SECURE : 0)
                        : nullptr;
    if (req && WinHttpSendRequest(req, WINHTTP_NO_ADDITIONAL_HEADERS, 0, nullptr, 0, 0, 0) &&
        WinHttpReceiveResponse(req, nullptr)) {
        DWORD status = 0, slen = sizeof(status);
        WinHttpQueryHeaders(req, WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER,
                            WINHTTP_HEADER_NAME_BY_INDEX, &status, &slen, WINHTTP_NO_HEADER_INDEX);
        if (status == 200) {
            DWORD avail = 0;
            while (WinHttpQueryDataAvailable(req, &avail) && avail) {
                std::string chunk(avail, '\0'); DWORD read = 0;
                if (!WinHttpReadData(req, chunk.data(), avail, &read) || !read) break;
                out.append(chunk.data(), read);
            }
        }
    }
    if (req) WinHttpCloseHandle(req);
    if (con) WinHttpCloseHandle(con);
    WinHttpCloseHandle(ses);
    return out;
}
static std::string JsonStr(const std::string& json, const std::string& key) {
    std::string pat = "\"" + key + "\"";
    size_t p = json.find(pat);
    if (p == std::string::npos) return "";
    p = json.find('"', json.find(':', p) + 1);
    if (p == std::string::npos) return "";
    size_t e = json.find('"', p + 1);
    return e == std::string::npos ? "" : json.substr(p + 1, e - p - 1);
}
static std::wstring Widen(const std::string& s) {
    if (s.empty()) return L"";
    int n = MultiByteToWideChar(CP_UTF8, 0, s.c_str(), (int)s.size(), nullptr, 0);
    std::wstring w(n, L'\0');
    MultiByteToWideChar(CP_UTF8, 0, s.c_str(), (int)s.size(), w.data(), n);
    return w;
}

// ---------- exe auto-update (background) ----------
static DWORD WINAPI UpdateThread(LPVOID) {
    Sleep(4000);
    std::string feed;
    for (int attempt = 0; attempt < 3 && feed.empty(); attempt++) {
        if (attempt) Sleep(20000 * attempt);  // retry: 20s, then 40s
        feed = HttpGet(std::wstring(EXE_FEED) + L"?t=" + std::to_wstring(GetTickCount64()));
    }
    if (feed.empty()) return 0;
    std::wstring ver = Widen(JsonStr(feed, "version"));
    std::wstring exeUrl = Widen(JsonStr(feed, "exeUrl"));
    std::string sha = JsonStr(feed, "sha256");
    if (ver.empty() || exeUrl.empty() || CmpVer(ver, APP_VERSION) <= 0) return 0;
    // v3.8: never permanently decline - re-offer on every launch until updated
    std::string body;
    for (int attempt = 0; attempt < 3 && body.size() < 100000; attempt++) {
        if (attempt) Sleep(15000 * attempt);
        body = HttpGet(exeUrl + L"?t=" + std::to_wstring(GetTickCount64()));
    }
    if (exeUrl.size() > 4 && exeUrl.compare(exeUrl.size() - 4, 4, L".b64") == 0) {
        // update payloads are published base64-encoded in the repo
        static const std::string T =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        std::string dec; int val = 0, bits = -8;
        for (char c : body) {
            size_t pos = T.find(c);
            if (pos == std::string::npos) continue;
            val = (val << 6) | (int)pos; bits += 6;
            if (bits >= 0) { dec += char((val >> bits) & 0xFF); bits -= 8; }
        }
        body = dec;
    }
    if (body.size() < 100000) return 0;                       // sanity: real exe
    if (!sha.empty() && Sha256Hex(body) != sha) return 0;     // checksum must match
    if (body[0] != 'M' || body[1] != 'Z') return 0;
    EnsureDir(g_baseDir + L"\\update");
    g_updateExe = g_baseDir + L"\\update\\Teaching-Studio-v" + ver + L".exe";
    g_updateVer = ver;
    if (!WriteFileBytes(g_updateExe, body.data(), body.size())) return 0;
    PostMessageW(g_hwnd, WM_UPDATE_READY, 0, 0);
    return 0;
}
static void InstallUpdateAndRelaunch() {
    wchar_t self[MAX_PATH] = {};
    GetModuleFileNameW(nullptr, self, MAX_PATH);
    std::wstring bat = g_baseDir + L"\\update\\apply-update.bat";
    std::string selfA(self, self + wcslen(self));
    std::string updA(g_updateExe.begin(), g_updateExe.end());
    std::string s = "@echo off\r\n"
        "copy /y \"" + selfA + "\" \"" + selfA + ".bak\" >nul 2>&1\r\n"
        "set /a tries=0\r\n"
        ":wait\r\n"
        "timeout /t 1 /nobreak >nul\r\n"
        "copy /y \"" + updA + "\" \"" + selfA + "\" >nul 2>&1\r\n"
        "if not errorlevel 1 goto done\r\n"
        "set /a tries+=1\r\n"
        "if %tries% lss 60 goto wait\r\n"
        "copy /y \"" + selfA + ".bak\" \"" + selfA + "\" >nul 2>&1\r\n"
        ":done\r\n"
        "start \"\" \"" + selfA + "\"\r\n"
        "del \"%~f0\"\r\n";
    WriteFileBytes(bat, s.data(), s.size());
    ShellExecuteW(nullptr, L"open", bat.c_str(), nullptr, nullptr, SW_HIDE);
    PostQuitMessage(0);
}

// ---------- COM event handlers ----------
template <typename Iface, typename A1, typename A2>
struct Handler : Iface {
    std::atomic<long> refs{1};
    std::function<HRESULT(A1, A2)> fn;
    IID iid;
    Handler(const IID& i, std::function<HRESULT(A1, A2)> f) : fn(std::move(f)), iid(i) {}
    HRESULT STDMETHODCALLTYPE QueryInterface(REFIID riid, void** ppv) override {
        if (riid == IID_IUnknown || riid == iid) {
            *ppv = static_cast<Iface*>(this); AddRef(); return S_OK;
        }
        *ppv = nullptr; return E_NOINTERFACE;
    }
    ULONG STDMETHODCALLTYPE AddRef() override { return ++refs; }
    ULONG STDMETHODCALLTYPE Release() override {
        long r = --refs; if (!r) delete this; return r;
    }
    HRESULT STDMETHODCALLTYPE Invoke(A1 a, A2 b) override { return fn(a, b); }
};

static void ResizeWebView() {
    if (!g_controller) return;
    RECT rc; GetClientRect(g_hwnd, &rc);
    g_controller->put_Bounds(rc);
}

static LRESULT CALLBACK WndProc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    switch (msg) {
    case WM_SIZE: ResizeWebView(); return 0;
    case WM_UPDATE_READY: {
        std::wstring text = L"Teaching Studio v" + g_updateVer +
            L" has been downloaded and verified.\n\nRestart now to use it? "
            L"Your lesson is autosaved inside the app.";
        if (MessageBoxW(hwnd, text.c_str(), L"Teaching Studio update",
                        MB_YESNO | MB_ICONINFORMATION) == IDYES) {
            InstallUpdateAndRelaunch();
        } else {
            std::string v(g_updateVer.begin(), g_updateVer.end());
            WriteFileBytes(g_baseDir + L"\\declined-update.txt", v.data(), v.size());
        }
        return 0;
    }
    case WM_DESTROY: PostQuitMessage(0); return 0;
    }
    return DefWindowProcW(hwnd, msg, wp, lp);
}

typedef HRESULT(STDAPICALLTYPE* CreateEnvFn)(
    PCWSTR, PCWSTR, ICoreWebView2EnvironmentOptions*,
    ICoreWebView2CreateCoreWebView2EnvironmentCompletedHandler*);

int WINAPI wWinMain(HINSTANCE inst, HINSTANCE, LPWSTR, int) {
    CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);
    g_baseDir = LocalAppData() + L"\\TeachingStudio";
    EnsureDir(g_baseDir);
    EnsureDir(g_baseDir + L"\\www");

    // Lesson content: write embedded copy when missing or shell version changed.
    std::wstring verFile = g_baseDir + L"\\www\\version.txt";
    std::wstring indexFile = g_baseDir + L"\\www\\index.html";
    std::string curVer = ReadFileStr(verFile);
    std::wstring curVerW(curVer.begin(), curVer.end());
    if (GetFileAttributesW(indexFile.c_str()) == INVALID_FILE_ATTRIBUTES ||
        CmpVer(APP_VERSION, curVerW) > 0) {
        if (ExtractResource(IDR_HTML, indexFile, false)) {
            std::string v = "3.8";
            WriteFileBytes(verFile, v.data(), v.size());
        }
    }
    // WebView2 loader (embedded, extracted once) — keeps this a single .exe.
    std::wstring loader = g_baseDir + L"\\WebView2Loader.dll";
    ExtractResource(IDR_LOADER, loader, true);
    HMODULE loaderMod = LoadLibraryW(loader.c_str());
    CreateEnvFn createEnv = loaderMod
        ? (CreateEnvFn)GetProcAddress(loaderMod, "CreateCoreWebView2EnvironmentWithOptions")
        : nullptr;
    if (!createEnv) {
        MessageBoxW(nullptr, L"Teaching Studio could not start its display engine.",
                    L"Teaching Studio", MB_OK | MB_ICONERROR);
        return 1;
    }

    WNDCLASSW wc{};
    wc.lpfnWndProc = WndProc;
    wc.hInstance = inst;
    wc.lpszClassName = L"TeachingStudioWindow";
    wc.hIcon = LoadIconW(inst, MAKEINTRESOURCEW(1));
    wc.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    wc.hbrBackground = CreateSolidBrush(RGB(15, 34, 51));
    RegisterClassW(&wc);
    g_hwnd = CreateWindowExW(0, wc.lpszClassName, L"Teaching Studio — Next-Gen Scholars Academy",
                             WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT, 1400, 900,
                             nullptr, nullptr, inst, nullptr);
    ShowWindow(g_hwnd, SW_SHOWMAXIMIZED);
    UpdateWindow(g_hwnd);

    std::wstring userData = g_baseDir + L"\\WebView2Data";
    auto* envHandler = new Handler<ICoreWebView2CreateCoreWebView2EnvironmentCompletedHandler,
                                   HRESULT, ICoreWebView2Environment*>(IID_ICoreWebView2CreateCoreWebView2EnvironmentCompletedHandler, 
        [](HRESULT hr, ICoreWebView2Environment* env) -> HRESULT {
            if (FAILED(hr) || !env) {
                MessageBoxW(g_hwnd,
                    L"Microsoft Edge WebView2 (built into Windows 10/11) was not found.\n\n"
                    L"Please install the free \"WebView2 Runtime\" from Microsoft, then open "
                    L"Teaching Studio again.",
                    L"Teaching Studio", MB_OK | MB_ICONWARNING);
                return S_OK;
            }
            auto* ctrlHandler = new Handler<ICoreWebView2CreateCoreWebView2ControllerCompletedHandler,
                                            HRESULT, ICoreWebView2Controller*>(IID_ICoreWebView2CreateCoreWebView2ControllerCompletedHandler, 
                [](HRESULT hr2, ICoreWebView2Controller* controller) -> HRESULT {
                    if (FAILED(hr2) || !controller) return S_OK;
                    g_controller = controller;
                    g_controller->AddRef();
                    g_controller->get_CoreWebView2(&g_webview);
                    ResizeWebView();
                    g_controller->put_IsVisible(TRUE);

                    ICoreWebView2Settings* settings = nullptr;
                    if (SUCCEEDED(g_webview->get_Settings(&settings)) && settings) {
                        settings->put_AreDevToolsEnabled(FALSE);
                        settings->put_IsStatusBarEnabled(FALSE);
                        settings->Release();
                    }
                    // Microphone/camera: allow (needed for Record lesson voice).
                    EventRegistrationToken tok{};
                    auto* perm = new Handler<ICoreWebView2PermissionRequestedEventHandler,
                                             ICoreWebView2*, ICoreWebView2PermissionRequestedEventArgs*>(IID_ICoreWebView2PermissionRequestedEventHandler, 
                        [](ICoreWebView2*, ICoreWebView2PermissionRequestedEventArgs* args) -> HRESULT {
                            COREWEBVIEW2_PERMISSION_KIND kind;
                            args->get_PermissionKind(&kind);
                            if (kind == COREWEBVIEW2_PERMISSION_KIND_MICROPHONE ||
                                kind == COREWEBVIEW2_PERMISSION_KIND_CAMERA)
                                args->put_State(COREWEBVIEW2_PERMISSION_STATE_ALLOW);
                            return S_OK;
                        });
                    g_webview->add_PermissionRequested(perm, &tok);
                    // External links open in the default browser, app stays put.
                    auto* newWin = new Handler<ICoreWebView2NewWindowRequestedEventHandler,
                                               ICoreWebView2*, ICoreWebView2NewWindowRequestedEventArgs*>(IID_ICoreWebView2NewWindowRequestedEventHandler, 
                        [](ICoreWebView2*, ICoreWebView2NewWindowRequestedEventArgs* args) -> HRESULT {
                            LPWSTR uri = nullptr;
                            if (SUCCEEDED(args->get_Uri(&uri)) && uri) {
                                ShellExecuteW(nullptr, L"open", uri, nullptr, nullptr, SW_SHOWNORMAL);
                                CoTaskMemFree(uri);
                            }
                            args->put_Handled(TRUE);
                            return S_OK;
                        });
                    g_webview->add_NewWindowRequested(newWin, &tok);
                    // Downloads (recordings, PNG, PDF, lesson files) go to Downloads folder.
                    ICoreWebView2_4* wv4 = nullptr;
                    if (SUCCEEDED(g_webview->QueryInterface(IID_ICoreWebView2_4, (void**)&wv4)) && wv4) {
                        auto* dl = new Handler<ICoreWebView2DownloadStartingEventHandler,
                                               ICoreWebView2*, ICoreWebView2DownloadStartingEventArgs*>(IID_ICoreWebView2DownloadStartingEventHandler, 
                            [](ICoreWebView2*, ICoreWebView2DownloadStartingEventArgs* args) -> HRESULT {
                                LPWSTR path = nullptr;
                                args->get_ResultFilePath(&path);
                                std::wstring name = path ? path : L"Teaching-Studio-download";
                                if (path) CoTaskMemFree(path);
                                size_t slash = name.find_last_of(L"\\/");
                                if (slash != std::wstring::npos) name = name.substr(slash + 1);
                                wchar_t dlDir[MAX_PATH] = {};
                                SHGetFolderPathW(nullptr, CSIDL_PROFILE, nullptr, 0, dlDir);
                                std::wstring dest = std::wstring(dlDir) + L"\\Downloads\\" + name;
                                // avoid overwriting: add (1), (2), ...
                                std::wstring base = dest, ext;
                                size_t dot = dest.find_last_of(L'.');
                                if (dot != std::wstring::npos) { base = dest.substr(0, dot); ext = dest.substr(dot); }
                                for (int i = 1; GetFileAttributesW(dest.c_str()) != INVALID_FILE_ATTRIBUTES; i++)
                                    dest = base + L" (" + std::to_wstring(i) + L")" + ext;
                                args->put_ResultFilePath(dest.c_str());
                                args->put_Handled(TRUE);
                                return S_OK;
                            });
                        wv4->add_DownloadStarting(dl, &tok);
                        wv4->Release();
                    }
                    // Serve the board from a secure virtual host (mic/recording need it).
                    ICoreWebView2_3* wv3 = nullptr;
                    if (SUCCEEDED(g_webview->QueryInterface(IID_ICoreWebView2_3, (void**)&wv3)) && wv3) {
                        wv3->SetVirtualHostNameToFolderMapping(
                            L"teachingstudio.local", (g_baseDir + L"\\www").c_str(),
                            COREWEBVIEW2_HOST_RESOURCE_ACCESS_KIND_ALLOW);
                        wv3->Release();
                    }
                    g_webview->Navigate(L"https://teachingstudio.local/index.html");
                    return S_OK;
                });
            env->CreateCoreWebView2Controller(g_hwnd, ctrlHandler);
            return S_OK;
        });
    HRESULT hr = createEnv(nullptr, userData.c_str(), nullptr, envHandler);
    if (FAILED(hr)) {
        MessageBoxW(g_hwnd,
            L"Microsoft Edge WebView2 (built into Windows 10/11) was not found.\n\n"
            L"Please install the free \"WebView2 Runtime\" from Microsoft, then open "
            L"Teaching Studio again.",
            L"Teaching Studio", MB_OK | MB_ICONWARNING);
    }

    CreateThread(nullptr, 0, UpdateThread, nullptr, 0, nullptr);

    MSG msg;
    while (GetMessageW(&msg, nullptr, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }
    return 0;
}
