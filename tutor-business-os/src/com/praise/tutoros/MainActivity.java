package com.praise.tutoros;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    static final int VERSION_CODE = 1;
    static final String VERSION_NAME = "1.0";
    static final String UPDATE_URL = "https://raw.githubusercontent.com/Thetechfluencer/teaching-studio-android/main/tutor-business-os/releases/version.json";
    static final int NAVY = Color.rgb(11,61,145), TEAL = Color.rgb(0,137,123), AMBER = Color.rgb(255,160,0),
        BG = Color.rgb(244,247,251), CARD = Color.WHITE, MUTED = Color.rgb(90,101,120), RED = Color.rgb(198,40,40);
    JSONObject db;
    LinearLayout root, content, nav;
    String tab = "Home";
    String search = "";
    final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    // ---------- storage ----------
    File dbFile(){ return new File(getFilesDir(), "tutoros.json"); }
    void load(){
        try{
            if(dbFile().exists()){
                byte[] b = readAll(new FileInputStream(dbFile()));
                db = new JSONObject(new String(b, StandardCharsets.UTF_8));
            } else db = new JSONObject();
        }catch(Exception e){ db = new JSONObject(); }
        for(String k : new String[]{"students","lessons","payments","assignments","reminders"})
            if(!db.has(k)) try{ db.put(k, new JSONArray()); }catch(Exception ignored){}
        if(!db.has("seeded")){
            try{
                db.put("seeded", true);
                addSeed("students", new String[][]{{"name","Sample Student (tap to edit)"},{"subject","Mathematics"},{"level","IGCSE"},{"parent","Parent name"},{"phone","+2347039540057"},{"fee","25000"},{"currency","NGN"},{"notes","Delete or edit this sample."}});
            }catch(Exception ignored){}
            save();
        }
    }
    void addSeed(String arr, String[][] kv) throws Exception{
        JSONObject o = new JSONObject(); o.put("id", System.currentTimeMillis());
        for(String[] p: kv) o.put(p[0], p[1]);
        db.getJSONArray(arr).put(o);
    }
    void save(){
        try{
            File tmp = new File(getFilesDir(), "tutoros.json.tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(db.toString().getBytes(StandardCharsets.UTF_8)); fos.close();
            if(dbFile().exists()) dbFile().delete();
            tmp.renameTo(dbFile());
        }catch(Exception e){ toast("Save failed: "+e.getMessage()); }
    }
    JSONArray arr(String k){ try{ return db.getJSONArray(k); }catch(Exception e){ return new JSONArray(); } }
    static byte[] readAll(InputStream in) throws Exception{
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
        while((n = in.read(buf)) > 0) o.write(buf,0,n); in.close(); return o.toByteArray();
    }
    static String s(JSONObject o, String k){ return o==null?"":o.optString(k,""); }
    static double d(JSONObject o, String k){ try{ return Double.parseDouble(s(o,k).replaceAll("[^0-9.\\-]","")); }catch(Exception e){ return 0; } }
    String today(){ return DF.format(new Date()); }
    String money(String cur, double v){
        String sym = "USD".equalsIgnoreCase(cur)?"$":("GBP".equalsIgnoreCase(cur)?"£":"₦");
        return sym + String.format(Locale.US, "%,.0f", v);
    }

    // ---------- ui helpers ----------
    int dp(int v){ return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    TextView tv(String t, int size, int color, boolean bold){
        TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color);
        if(bold) v.setTypeface(Typeface.DEFAULT_BOLD); v.setPadding(dp(4),dp(2),dp(4),dp(2)); return v;
    }
    Button btn(String t, int bg, View.OnClickListener l){
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackgroundColor(bg); b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
        p.setMargins(dp(3),dp(3),dp(3),dp(3)); b.setLayoutParams(p); return b;
    }
    LinearLayout card(){
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(CARD); c.setPadding(dp(14),dp(10),dp(14),dp(10)); c.setElevation(dp(2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(8),dp(5),dp(8),dp(5)); c.setLayoutParams(p); return c;
    }
    LinearLayout row(){ LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL); return r; }
    void toast(String m){ Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }
    void header(String title, String sub){
        LinearLayout h = new LinearLayout(this); h.setOrientation(LinearLayout.VERTICAL);
        h.setBackgroundColor(NAVY); h.setPadding(dp(16),dp(14),dp(16),dp(12));
        h.addView(tv(title, 24, Color.WHITE, true));
        h.addView(tv(sub, 13, Color.rgb(200,220,255), false));
        content.addView(h);
    }
    void section(String t){ TextView v = tv(t, 17, NAVY, true); v.setPadding(dp(14),dp(14),dp(14),dp(2)); content.addView(v); }
    void empty(String t){ TextView v = tv(t, 14, MUTED, false); v.setPadding(dp(14),dp(8),dp(14),dp(8)); content.addView(v); }

    interface FormDone { void done(Map<String,String> v); }
    void form(String title, String[] labels, String[] values, boolean[] numeric, FormDone done){
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(18),dp(8),dp(18),dp(8));
        final EditText[] ets = new EditText[labels.length];
        for(int i=0;i<labels.length;i++){
            box.addView(tv(labels[i], 13, MUTED, true));
            EditText e = new EditText(this); e.setText(values!=null&&i<values.length?values[i]:"");
            e.setSingleLine(!labels[i].toLowerCase().contains("note"));
            if(numeric!=null && i<numeric.length && numeric[i]) e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
            ets[i]=e; box.addView(e);
        }
        sv.addView(box);
        new AlertDialog.Builder(this).setTitle(title).setView(sv)
            .setPositiveButton("Save", (dg,w)->{
                Map<String,String> m = new HashMap<>();
                for(int i=0;i<labels.length;i++) m.put(labels[i], ets[i].getText().toString().trim());
                done.done(m);
            }).setNegativeButton("Cancel", null).show();
    }
    void actions(String title, String[] items, DialogInterface.OnClickListener l){
        new AlertDialog.Builder(this).setTitle(title).setItems(items, l).show();
    }
    void confirmDelete(String what, Runnable r){
        new AlertDialog.Builder(this).setTitle("Delete "+what+"?")
            .setMessage("This cannot be undone.")
            .setPositiveButton("Delete",(d,w)->r.run()).setNegativeButton("Cancel",null).show();
    }
    void removeAt(String key, int idx){
        JSONArray a = arr(key), n = new JSONArray();
        for(int i=0;i<a.length();i++) if(i!=idx) n.put(a.optJSONObject(i));
        try{ db.put(key,n); }catch(Exception ignored){}
        save(); render();
    }
    List<String> studentNames(){
        List<String> out = new ArrayList<>();
        JSONArray a = arr("students");
        for(int i=0;i<a.length();i++) out.add(s(a.optJSONObject(i),"name"));
        return out;
    }
    void pickStudent(FormDone done){
        List<String> names = studentNames();
        if(names.isEmpty()){ toast("Add a student first."); return; }
        new AlertDialog.Builder(this).setTitle("Choose student")
            .setItems(names.toArray(new String[0]), (d,w)->{
                Map<String,String> m = new HashMap<>(); m.put("student", names.get(w)); done.done(m);
            }).show();
    }
    void whatsapp(String phone, String msg){
        String p = phone==null?"":phone.replaceAll("[^0-9]","");
        if(p.startsWith("0") && p.length()==11) p = "234"+p.substring(1);
        if(p.isEmpty()){ toast("No phone number saved."); return; }
        try{ startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/"+p+"?text="+Uri.encode(msg)))); }
        catch(Exception e){ toast("WhatsApp not available."); }
    }
    void shareText(String title, String msg){
        Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, title); i.putExtra(Intent.EXTRA_TEXT, msg);
        startActivity(Intent.createChooser(i, title));
    }

    // ---------- lifecycle / shell ----------
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        load();
        if(Build.VERSION.SDK_INT>=33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        HorizontalScrollView hsv = new HorizontalScrollView(this); hsv.setBackgroundColor(Color.WHITE);
        nav = new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setPadding(dp(4),dp(4),dp(4),dp(6));
        hsv.addView(nav); root.addView(hsv);
        setContentView(root);
        render();
        checkUpdate(false);
    }
    @Override protected void onResume(){ super.onResume(); if(content!=null) render(); }
    void render(){
        content.removeAllViews(); nav.removeAllViews();
        String[] tabs = {"Home","Students","Lessons","Money","Tasks","Reports","More"};
        for(String t: tabs){
            Button b = btn(t, t.equals(tab)?TEAL:NAVY, v->{ tab=t; render(); });
            b.setTextSize(13); nav.addView(b);
        }
        switch(tab){
            case "Students": students(); break;
            case "Lessons": lessons(); break;
            case "Money": moneyTab(); break;
            case "Tasks": tasks(); break;
            case "Reports": reports(); break;
            case "More": more(); break;
            default: home();
        }
    }

    // ---------- Home ----------
    void statCard(LinearLayout parent, String label, String value, int color){
        LinearLayout c = card();
        c.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(tv(value, 20, color, true)); c.addView(tv(label, 12, MUTED, false));
        parent.addView(c);
    }
    void home(){
        header("Tutor Business OS", "Next-Gen Scholars Academy • "+today());
        JSONArray st = arr("students"), le = arr("lessons"), pa = arr("payments"), as = arr("assignments");
        int todayLessons=0, pendingTasks=0, overdue=0;
        Map<String,Double> unpaid = new TreeMap<>(), monthIncome = new TreeMap<>();
        String month = today().substring(0,7);
        for(int i=0;i<le.length();i++){ JSONObject o=le.optJSONObject(i);
            if(today().equals(s(o,"date")) && !"Cancelled".equalsIgnoreCase(s(o,"status"))) todayLessons++; }
        for(int i=0;i<pa.length();i++){ JSONObject o=pa.optJSONObject(i); String cur=s(o,"currency").isEmpty()?"NGN":s(o,"currency").toUpperCase();
            if("Paid".equalsIgnoreCase(s(o,"status"))){ if(s(o,"date").startsWith(month)) monthIncome.put(cur, monthIncome.getOrDefault(cur,0.0)+d(o,"amount")); }
            else unpaid.put(cur, unpaid.getOrDefault(cur,0.0)+d(o,"amount")); }
        for(int i=0;i<as.length();i++){ JSONObject o=as.optJSONObject(i);
            if(!"Done".equalsIgnoreCase(s(o,"status"))){ pendingTasks++; if(s(o,"due").compareTo(today())<0 && !s(o,"due").isEmpty()) overdue++; } }
        LinearLayout r1 = row(); statCard(r1,"Students",""+st.length(),NAVY); statCard(r1,"Lessons today",""+todayLessons,TEAL); content.addView(r1);
        LinearLayout r2 = row();
        statCard(r2,"Income this month", monthIncome.isEmpty()?"₦0":joinMoney(monthIncome), TEAL);
        statCard(r2,"Unpaid / owing", unpaid.isEmpty()?"₦0":joinMoney(unpaid), RED);
        content.addView(r2);
        LinearLayout r3 = row(); statCard(r3,"Assignments pending",""+pendingTasks,AMBER); statCard(r3,"Overdue",""+overdue,RED); content.addView(r3);

        section("Quick actions");
        LinearLayout q = row();
        q.addView(btn("+ Student",TEAL,v->{tab="Students";render();addStudent();}));
        q.addView(btn("+ Lesson",NAVY,v->addLesson()));
        q.addView(btn("+ Payment",TEAL,v->addPayment()));
        content.addView(q);
        LinearLayout q2 = row();
        q2.addView(btn("Whiteboard",AMBER,v->openWhiteboard()));
        q2.addView(btn("Reminders",NAVY,v->{tab="More";render();}));
        q2.addView(btn("Reports",TEAL,v->{tab="Reports";render();}));
        content.addView(q2);

        section("Today's lessons");
        boolean any=false;
        for(int i=0;i<le.length();i++){ JSONObject o=le.optJSONObject(i);
            if(today().equals(s(o,"date"))){ any=true; lessonCard(o,i); } }
        if(!any) empty("No lessons today. Tap + Lesson to schedule one.");
        section("Upcoming lessons");
        List<JSONObject> up = new ArrayList<>();
        for(int i=0;i<le.length();i++){ JSONObject o=le.optJSONObject(i);
            if(s(o,"date").compareTo(today())>0) up.add(o); }
        up.sort((a,b)->(s(a,"date")+s(a,"time")).compareTo(s(b,"date")+s(b,"time")));
        if(up.isEmpty()) empty("Nothing upcoming yet.");
        for(int i=0;i<Math.min(5,up.size());i++){
            JSONObject o=up.get(i); LinearLayout c=card();
            c.addView(tv(s(o,"student")+" — "+s(o,"topic"),16,NAVY,true));
            c.addView(tv(s(o,"date")+"  "+s(o,"time")+"  •  "+s(o,"status"),13,MUTED,false));
            content.addView(c);
        }
        section("Who owes money");
        boolean owe=false;
        for(int i=0;i<pa.length();i++){ JSONObject o=pa.optJSONObject(i);
            if(!"Paid".equalsIgnoreCase(s(o,"status"))){ owe=true;
                LinearLayout c=card();
                c.addView(tv(s(o,"student")+" owes "+money(s(o,"currency"),d(o,"amount")),16,RED,true));
                c.addView(tv("Due / recorded: "+s(o,"date")+"  "+s(o,"note"),13,MUTED,false));
                content.addView(c);
            } }
        if(!owe) empty("Nobody owes you. Well done.");
    }
    String joinMoney(Map<String,Double> m){
        StringBuilder sb=new StringBuilder();
        for(Map.Entry<String,Double> e:m.entrySet()){ if(sb.length()>0) sb.append("  "); sb.append(money(e.getKey(),e.getValue())); }
        return sb.toString();
    }

    // ---------- Students ----------
    void students(){
        header("Students", arr("students").length()+" student(s) • works offline");
        LinearLayout r=row();
        final EditText se=new EditText(this); se.setHint("Search name, subject, level"); se.setText(search);
        r.addView(se, new LinearLayout.LayoutParams(0,dp(52),1f));
        r.addView(btn("Search",NAVY,v->{search=se.getText().toString().trim().toLowerCase();render();}));
        r.addView(btn("+ Add",TEAL,v->addStudent()));
        content.addView(r);
        JSONArray a=arr("students"); boolean any=false;
        for(int i=0;i<a.length();i++){ JSONObject o=a.optJSONObject(i);
            String hay=(s(o,"name")+" "+s(o,"subject")+" "+s(o,"level")).toLowerCase();
            if(!search.isEmpty() && !hay.contains(search)) continue;
            any=true; final int idx=i;
            LinearLayout c=card();
            c.addView(tv(s(o,"name"),18,NAVY,true));
            c.addView(tv(s(o,"subject")+" • "+s(o,"level")+" • Fee "+money(s(o,"currency"),d(o,"fee")),14,MUTED,false));
            c.addView(tv("Parent: "+s(o,"parent")+"  "+s(o,"phone"),13,MUTED,false));
            if(!s(o,"notes").isEmpty()) c.addView(tv(s(o,"notes"),13,MUTED,false));
            LinearLayout br=row();
            br.addView(btn("WhatsApp",TEAL,v->whatsapp(s(o,"phone"),"Hello "+s(o,"parent")+", this is Praise Edet from Next-Gen Scholars Academy regarding "+s(o,"name")+".")));
            br.addView(btn("Report",NAVY,v->studentReport(s(o,"name"), true)));
            br.addView(btn("Edit",AMBER,v->editStudent(idx)));
            c.addView(br);
            c.setOnLongClickListener(v->{ confirmDelete(s(o,"name"),()->removeAt("students",idx)); return true; });
            content.addView(c);
        }
        if(!any) empty("No students found. Tap + Add.");
        empty("Tip: long-press a student card to delete.");
    }
    String[] studentLabels={"Name","Subject","Level / Exam","Parent name","Parent WhatsApp","Fee","Currency (NGN/USD/GBP)","Notes"};
    void addStudent(){
        form("Add student", studentLabels, new String[]{"","Mathematics","IGCSE","","","","NGN",""},
            new boolean[]{false,false,false,false,false,true,false,false}, v->{
            try{ JSONObject o=new JSONObject(); o.put("id",System.currentTimeMillis());
                o.put("name",v.get("Name")); o.put("subject",v.get("Subject")); o.put("level",v.get("Level / Exam"));
                o.put("parent",v.get("Parent name")); o.put("phone",v.get("Parent WhatsApp"));
                o.put("fee",v.get("Fee")); o.put("currency",v.get("Currency (NGN/USD/GBP)")); o.put("notes",v.get("Notes"));
                if(s(o,"name").isEmpty()){toast("Name is required.");return;}
                arr("students").put(o); save(); tab="Students"; render(); toast("Student added.");
            }catch(Exception e){ toast(e.getMessage()); }
        });
    }
    void editStudent(int idx){
        JSONObject o=arr("students").optJSONObject(idx); if(o==null) return;
        form("Edit student", studentLabels,
            new String[]{s(o,"name"),s(o,"subject"),s(o,"level"),s(o,"parent"),s(o,"phone"),s(o,"fee"),s(o,"currency"),s(o,"notes")},
            new boolean[]{false,false,false,false,false,true,false,false}, v->{
            try{ o.put("name",v.get("Name")); o.put("subject",v.get("Subject")); o.put("level",v.get("Level / Exam"));
                o.put("parent",v.get("Parent name")); o.put("phone",v.get("Parent WhatsApp"));
                o.put("fee",v.get("Fee")); o.put("currency",v.get("Currency (NGN/USD/GBP)")); o.put("notes",v.get("Notes"));
                save(); render();
            }catch(Exception e){ toast(e.getMessage()); }
        });
    }
    JSONObject findStudent(String name){
        JSONArray a=arr("students");
        for(int i=0;i<a.length();i++){ JSONObject o=a.optJSONObject(i); if(name.equals(s(o,"name"))) return o; }
        return null;
    }

    // ---------- Lessons ----------
    void lessons(){
        header("Lessons", "Timetable, Meet links and attendance");
        LinearLayout r=row(); r.addView(btn("+ Add lesson",TEAL,v->addLesson())); content.addView(r);
        JSONArray a=arr("lessons");
        List<Integer> order=new ArrayList<>();
        for(int i=0;i<a.length();i++) order.add(i);
        order.sort((x,y)->{ JSONObject p=a.optJSONObject(x),q=a.optJSONObject(y);
            return (s(q,"date")+s(q,"time")).compareTo(s(p,"date")+s(p,"time")); });
        if(order.isEmpty()) empty("No lessons yet.");
        for(int idx: order) lessonCard(a.optJSONObject(idx), idx);
        empty("Tap a lesson for attendance, Meet link, edit or delete.");
    }
    void lessonCard(JSONObject o, int idx){
        LinearLayout c=card();
        c.addView(tv(s(o,"student")+" — "+s(o,"topic"),16,NAVY,true));
        c.addView(tv(s(o,"date")+"  "+s(o,"time")+"  •  "+s(o,"status"),13,
            "Done".equalsIgnoreCase(s(o,"status"))?TEAL:("Cancelled".equalsIgnoreCase(s(o,"status"))?RED:MUTED),false));
        if(!s(o,"notes").isEmpty()) c.addView(tv(s(o,"notes"),13,MUTED,false));
        c.setOnClickListener(v->actions(s(o,"student")+" — "+s(o,"topic"),
            new String[]{"Mark Done / attended","Mark Scheduled","Mark Cancelled","Open Meet link","Whiteboard","Edit","Delete"},
            (d,w)->{
                try{
                    if(w==0){o.put("status","Done");save();render();}
                    else if(w==1){o.put("status","Scheduled");save();render();}
                    else if(w==2){o.put("status","Cancelled");save();render();}
                    else if(w==3){ String link=s(o,"meet");
                        if(link.isEmpty()) toast("No Meet link saved for this lesson.");
                        else startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link.startsWith("http")?link:"https://"+link))); }
                    else if(w==4) openWhiteboard();
                    else if(w==5) editLesson(idx);
                    else confirmDelete("lesson",()->removeAt("lessons",idx));
                }catch(Exception e){ toast(e.getMessage()); }
            }));
        content.addView(c);
    }
    String[] lessonLabels={"Topic","Date (YYYY-MM-DD)","Time (HH:MM)","Google Meet link","Status (Scheduled/Done/Cancelled)","Notes"};
    void addLesson(){
        pickStudent(m->{
            String student=m.get("student");
            form("Lesson for "+student, lessonLabels, new String[]{"",today(),"16:00","","Scheduled",""}, null, v->{
                try{ JSONObject o=new JSONObject(); o.put("id",System.currentTimeMillis()); o.put("student",student);
                    o.put("topic",v.get("Topic")); o.put("date",v.get("Date (YYYY-MM-DD)")); o.put("time",v.get("Time (HH:MM)"));
                    o.put("meet",v.get("Google Meet link")); o.put("status",v.get("Status (Scheduled/Done/Cancelled)"));
                    o.put("notes",v.get("Notes"));
                    arr("lessons").put(o); save(); tab="Lessons"; render(); toast("Lesson saved.");
                }catch(Exception e){ toast(e.getMessage()); }
            });
        });
    }
    void editLesson(int idx){
        JSONObject o=arr("lessons").optJSONObject(idx); if(o==null) return;
        form("Edit lesson — "+s(o,"student"), lessonLabels,
            new String[]{s(o,"topic"),s(o,"date"),s(o,"time"),s(o,"meet"),s(o,"status"),s(o,"notes")}, null, v->{
            try{ o.put("topic",v.get("Topic")); o.put("date",v.get("Date (YYYY-MM-DD)")); o.put("time",v.get("Time (HH:MM)"));
                o.put("meet",v.get("Google Meet link")); o.put("status",v.get("Status (Scheduled/Done/Cancelled)"));
                o.put("notes",v.get("Notes")); save(); render();
            }catch(Exception e){ toast(e.getMessage()); }
        });
    }

    // ---------- Money ----------
    void moneyTab(){
        header("Money", "Payments, owing and monthly income");
        LinearLayout r=row();
        r.addView(btn("+ Payment",TEAL,v->addPayment()));
        r.addView(btn("Monthly report",NAVY,v->monthlyReport()));
        content.addView(r);
        Map<String,Double> paid=new TreeMap<>(), owing=new TreeMap<>();
        String month=today().substring(0,7);
        JSONArray a=arr("payments");
        for(int i=0;i<a.length();i++){ JSONObject o=a.optJSONObject(i);
            String cur=s(o,"currency").isEmpty()?"NGN":s(o,"currency").toUpperCase();
            if("Paid".equalsIgnoreCase(s(o,"status"))){ if(s(o,"date").startsWith(month)) paid.put(cur,paid.getOrDefault(cur,0.0)+d(o,"amount")); }
            else owing.put(cur,owing.getOrDefault(cur,0.0)+d(o,"amount")); }
        LinearLayout rr=row();
        statCard(rr,"Paid this month",paid.isEmpty()?"₦0":joinMoney(paid),TEAL);
        statCard(rr,"Still owing",owing.isEmpty()?"₦0":joinMoney(owing),RED);
        content.addView(rr);
        section("All payments");
        if(a.length()==0) empty("No payments recorded yet.");
        for(int i=a.length()-1;i>=0;i--){ JSONObject o=a.optJSONObject(i); final int idx=i;
            boolean isPaid="Paid".equalsIgnoreCase(s(o,"status"));
            LinearLayout c=card();
            c.addView(tv(s(o,"student")+" — "+money(s(o,"currency"),d(o,"amount")),16,isPaid?TEAL:RED,true));
            c.addView(tv(s(o,"status")+" • "+s(o,"date")+" • "+s(o,"method")+"  "+s(o,"note"),13,MUTED,false));
            LinearLayout br=row();
            if(!isPaid){
                br.addView(btn("Mark paid",TEAL,v->{try{o.put("status","Paid");o.put("date",today());save();render();}catch(Exception e){}}));
                br.addView(btn("Remind parent",AMBER,v->{
                    JSONObject st=findStudent(s(o,"student"));
                    whatsapp(st==null?"":s(st,"phone"),
                      "Hello "+(st==null?"":s(st,"parent"))+", gentle reminder from Next-Gen Scholars Academy: "+
                      money(s(o,"currency"),d(o,"amount"))+" for "+s(o,"student")+" is outstanding. Thank you. — Praise Edet");
                }));
            }
            br.addView(btn("Delete",RED,v->confirmDelete("payment",()->removeAt("payments",idx))));
            c.addView(br); content.addView(c);
        }
    }
    void addPayment(){
        pickStudent(m->{
            String student=m.get("student"); JSONObject st=findStudent(student);
            String[] labels={"Amount","Currency (NGN/USD/GBP)","Date (YYYY-MM-DD)","Status (Paid/Unpaid)","Method (Transfer/Cash/Card)","Note"};
            form("Payment — "+student, labels,
                new String[]{st==null?"":s(st,"fee"), st==null?"NGN":s(st,"currency"), today(), "Paid", "Transfer", ""},
                new boolean[]{true,false,false,false,false,false}, v->{
                try{ JSONObject o=new JSONObject(); o.put("id",System.currentTimeMillis()); o.put("student",student);
                    o.put("amount",v.get("Amount")); o.put("currency",v.get("Currency (NGN/USD/GBP)"));
                    o.put("date",v.get("Date (YYYY-MM-DD)")); o.put("status",v.get("Status (Paid/Unpaid)"));
                    o.put("method",v.get("Method (Transfer/Cash/Card)")); o.put("note",v.get("Note"));
                    arr("payments").put(o); save(); tab="Money"; render(); toast("Payment saved.");
                }catch(Exception e){ toast(e.getMessage()); }
            });
        });
    }
    void monthlyReport(){
        String month=today().substring(0,7);
        StringBuilder sb=new StringBuilder("Next-Gen Scholars Academy — income report "+month+"\n\n");
        Map<String,Double> paid=new TreeMap<>(), owing=new TreeMap<>();
        JSONArray a=arr("payments");
        for(int i=0;i<a.length();i++){ JSONObject o=a.optJSONObject(i);
            String cur=s(o,"currency").isEmpty()?"NGN":s(o,"currency").toUpperCase();
            if("Paid".equalsIgnoreCase(s(o,"status")) && s(o,"date").startsWith(month)){
                paid.put(cur,paid.getOrDefault(cur,0.0)+d(o,"amount"));
                sb.append("PAID  ").append(s(o,"date")).append("  ").append(s(o,"student")).append("  ").append(money(cur,d(o,"amount"))).append("\n");
            } else if(!"Paid".equalsIgnoreCase(s(o,"status"))){
                owing.put(cur,owing.getOrDefault(cur,0.0)+d(o,"amount"));
                sb.append("OWING ").append(s(o,"student")).append("  ").append(money(cur,d(o,"amount"))).append("\n");
            } }
        sb.append("\nTotal paid this month: ").append(paid.isEmpty()?"₦0":joinMoney(paid));
        sb.append("\nTotal owing: ").append(owing.isEmpty()?"₦0":joinMoney(owing));
        sb.append("\n\n— Effiong Praise Edet");
        showReport("Monthly income report", sb.toString());
    }

    // ---------- Assignments / Tasks ----------
    void tasks(){
        header("Assignments", "Homework, scores and deadlines");
        LinearLayout r=row(); r.addView(btn("+ Assignment",TEAL,v->addAssignment())); content.addView(r);
        JSONArray a=arr("assignments");
        if(a.length()==0) empty("No assignments yet.");
        for(int i=a.length()-1;i>=0;i--){ JSONObject o=a.optJSONObject(i); final int idx=i;
            boolean done="Done".equalsIgnoreCase(s(o,"status"));
            boolean over=!done && !s(o,"due").isEmpty() && s(o,"due").compareTo(today())<0;
            LinearLayout c=card();
            c.addView(tv(s(o,"student")+" — "+s(o,"title"),16,over?RED:NAVY,true));
            String score=s(o,"score").isEmpty()?"":"  Score: "+s(o,"score")+"/"+s(o,"max");
            c.addView(tv("Due "+s(o,"due")+" • "+s(o,"status")+score,13,MUTED,false));
            LinearLayout br=row();
            if(!done) br.addView(btn("Mark done + score",TEAL,v->scoreAssignment(idx)));
            br.addView(btn("WhatsApp student/parent",NAVY,v->{
                JSONObject st=findStudent(s(o,"student"));
                whatsapp(st==null?"":s(st,"phone"),
                  "Hello, assignment reminder for "+s(o,"student")+": "+s(o,"title")+" is due "+s(o,"due")+". — Praise Edet, Next-Gen Scholars Academy");
            }));
            br.addView(btn("Delete",RED,v->confirmDelete("assignment",()->removeAt("assignments",idx))));
            c.addView(br); content.addView(c);
        }
    }
    void addAssignment(){
        pickStudent(m->{
            String student=m.get("student");
            String[] labels={"Assignment title","Due date (YYYY-MM-DD)","Maximum score"};
            form("Assignment — "+student, labels, new String[]{"",today(),"20"},
                new boolean[]{false,false,true}, v->{
                try{ JSONObject o=new JSONObject(); o.put("id",System.currentTimeMillis()); o.put("student",student);
                    o.put("title",v.get("Assignment title")); o.put("due",v.get("Due date (YYYY-MM-DD)"));
                    o.put("max",v.get("Maximum score")); o.put("score",""); o.put("status","Pending");
                    arr("assignments").put(o); save(); tab="Tasks"; render();
                }catch(Exception e){ toast(e.getMessage()); }
            });
        });
    }
    void scoreAssignment(int idx){
        JSONObject o=arr("assignments").optJSONObject(idx); if(o==null) return;
        form("Score — "+s(o,"title"), new String[]{"Score achieved"}, new String[]{s(o,"score")},
            new boolean[]{true}, v->{
            try{ o.put("score",v.get("Score achieved")); o.put("status","Done"); save(); render(); }
            catch(Exception e){ toast(e.getMessage()); }
        });
    }

    // ---------- Reports ----------
    void reports(){
        header("Reports", "Parent progress reports, ready to send");
        LinearLayout r=row(); r.addView(btn("Monthly income report",NAVY,v->monthlyReport())); content.addView(r);
        section("Student progress reports");
        JSONArray a=arr("students");
        if(a.length()==0) empty("Add a student first.");
        for(int i=0;i<a.length();i++){ JSONObject o=a.optJSONObject(i);
            LinearLayout c=card();
            c.addView(tv(s(o,"name"),16,NAVY,true));
            c.addView(tv(s(o,"subject")+" • "+s(o,"level"),13,MUTED,false));
            LinearLayout br=row();
            br.addView(btn("View report",TEAL,v->studentReport(s(o,"name"),false)));
            br.addView(btn("Send to parent",AMBER,v->studentReport(s(o,"name"),true)));
            c.addView(br); content.addView(c);
        }
    }
    String buildStudentReport(String name){
        JSONObject st=findStudent(name);
        int lessonsDone=0, lessonsTotal=0, tasksDone=0, tasksTotal=0;
        double scoreSum=0, maxSum=0;
        JSONArray le=arr("lessons");
        for(int i=0;i<le.length();i++){ JSONObject o=le.optJSONObject(i);
            if(name.equals(s(o,"student")) && !"Cancelled".equalsIgnoreCase(s(o,"status"))){
                lessonsTotal++; if("Done".equalsIgnoreCase(s(o,"status"))) lessonsDone++; } }
        JSONArray as=arr("assignments");
        StringBuilder recent=new StringBuilder();
        for(int i=0;i<as.length();i++){ JSONObject o=as.optJSONObject(i);
            if(name.equals(s(o,"student"))){ tasksTotal++;
                if("Done".equalsIgnoreCase(s(o,"status"))){ tasksDone++;
                    scoreSum+=d(o,"score"); maxSum+=d(o,"max");
                    recent.append("• ").append(s(o,"title")).append(": ").append(s(o,"score")).append("/").append(s(o,"max")).append("\n"); } } }
        Map<String,Double> owing=new TreeMap<>();
        JSONArray pa=arr("payments");
        for(int i=0;i<pa.length();i++){ JSONObject o=pa.optJSONObject(i);
            if(name.equals(s(o,"student")) && !"Paid".equalsIgnoreCase(s(o,"status"))){
                String cur=s(o,"currency").isEmpty()?"NGN":s(o,"currency").toUpperCase();
                owing.put(cur,owing.getOrDefault(cur,0.0)+d(o,"amount")); } }
        StringBuilder sb=new StringBuilder();
        sb.append("Next-Gen Scholars Academy — Progress Report\n\n");
        sb.append("Student: ").append(name).append("\n");
        if(st!=null) sb.append("Subject: ").append(s(st,"subject")).append("  Level: ").append(s(st,"level")).append("\n");
        sb.append("Date: ").append(today()).append("\n\n");
        sb.append("Lessons attended: ").append(lessonsDone).append(" of ").append(lessonsTotal).append("\n");
        sb.append("Assignments completed: ").append(tasksDone).append(" of ").append(tasksTotal).append("\n");
        if(maxSum>0) sb.append("Average assignment score: ").append(String.format(Locale.US,"%.0f%%",100*scoreSum/maxSum)).append("\n");
        if(recent.length()>0) sb.append("\nRecent work:\n").append(recent);
        sb.append("\nOutstanding balance: ").append(owing.isEmpty()?"None — fully paid. Thank you.":joinMoney(owing)).append("\n");
        sb.append("\nThank you for trusting Next-Gen Scholars Academy.\n— Effiong Praise Edet\nWhatsApp: +2347039540057");
        return sb.toString();
    }
    void studentReport(String name, boolean sendToParent){
        String report=buildStudentReport(name);
        if(sendToParent){
            JSONObject st=findStudent(name);
            whatsapp(st==null?"":s(st,"phone"), report);
        } else showReport("Report — "+name, report);
    }
    void showReport(String title, String body){
        TextView t=tv(body,14,Color.BLACK,false); t.setTextIsSelectable(true); t.setPadding(dp(18),dp(12),dp(18),dp(12));
        ScrollView sv=new ScrollView(this); sv.addView(t);
        new AlertDialog.Builder(this).setTitle(title).setView(sv)
            .setPositiveButton("Share", (d,w)->shareText(title,body))
            .setNeutralButton("Copy",(d,w)->{
                ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText(title,body)); toast("Copied.");
            }).setNegativeButton("Close",null).show();
    }

    // ---------- More: reminders, whiteboard, backup, update ----------
    void more(){
        header("More", "Reminders, whiteboard, backup and updates");
        section("Reminders");
        LinearLayout r=row(); r.addView(btn("+ Reminder",TEAL,v->addReminder())); content.addView(r);
        JSONArray a=arr("reminders");
        if(a.length()==0) empty("No reminders. Add one and your phone will notify you.");
        for(int i=a.length()-1;i>=0;i--){ JSONObject o=a.optJSONObject(i); final int idx=i;
            LinearLayout c=card();
            c.addView(tv(s(o,"title"),16,"Done".equalsIgnoreCase(s(o,"status"))?MUTED:NAVY,true));
            c.addView(tv(s(o,"date")+"  "+s(o,"time")+"  •  "+s(o,"status"),13,MUTED,false));
            LinearLayout br=row();
            if(!"Done".equalsIgnoreCase(s(o,"status")))
                br.addView(btn("Done",TEAL,v->{try{o.put("status","Done");save();render();}catch(Exception e){}}));
            br.addView(btn("Delete",RED,v->confirmDelete("reminder",()->removeAt("reminders",idx))));
            c.addView(br); content.addView(c);
        }
        section("Teaching whiteboard");
        LinearLayout wb=card();
        wb.addView(tv("Open Teaching Studio for your full whiteboard, or use the quick sketch board inside this app.",14,MUTED,false));
        LinearLayout br=row();
        br.addView(btn("Open Teaching Studio",AMBER,v->openTeachingStudio()));
        br.addView(btn("Quick sketch board",NAVY,v->startActivity(new Intent(this, BoardActivity.class))));
        wb.addView(br); content.addView(wb);

        section("Backup (offline data)");
        LinearLayout bk=card();
        bk.addView(tv("All data is stored on this phone only and works offline. Export a backup file regularly.",14,MUTED,false));
        LinearLayout br2=row();
        br2.addView(btn("Export backup",TEAL,v->exportBackup()));
        br2.addView(btn("Import backup",NAVY,v->importBackup()));
        bk.addView(br2); content.addView(bk);

        section("App update");
        LinearLayout up=card();
        up.addView(tv("Tutor Business OS v"+VERSION_NAME+" • Auto-update checks GitHub when you open the app (internet needed only for updates).",14,MUTED,false));
        LinearLayout br3=row();
        br3.addView(btn("Check for updates",TEAL,v->checkUpdate(true)));
        br3.addView(btn("Next-Gen app",NAVY,v->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://nextgen-scholar-ai.pages.dev")))));
        up.addView(br3); content.addView(up);
        empty("Built for Effiong Praise Edet • Next-Gen Scholars Academy");
    }
    void addReminder(){
        String[] labels={"Reminder","Date (YYYY-MM-DD)","Time (HH:MM)"};
        form("Add reminder", labels, new String[]{"",today(),"09:00"}, null, v->{
            try{ JSONObject o=new JSONObject(); long id=System.currentTimeMillis(); o.put("id",id);
                o.put("title",v.get("Reminder")); o.put("date",v.get("Date (YYYY-MM-DD)"));
                o.put("time",v.get("Time (HH:MM)")); o.put("status","Pending");
                arr("reminders").put(o); save(); scheduleReminder(o); render();
                toast("Reminder set. Your phone will notify you.");
            }catch(Exception e){ toast(e.getMessage()); }
        });
    }
    void scheduleReminder(JSONObject o){
        try{
            SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US);
            Date when=f.parse(s(o,"date")+" "+s(o,"time"));
            if(when==null || when.getTime()<=System.currentTimeMillis()) return;
            Intent i=new Intent(this, ReminderReceiver.class);
            i.putExtra("title", s(o,"title"));
            PendingIntent pi=PendingIntent.getBroadcast(this,(int)(o.optLong("id")%100000),i,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE);
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when.getTime(), pi);
        }catch(Exception ignored){}
    }
    public static class ReminderReceiver extends BroadcastReceiver{
        @Override public void onReceive(Context ctx, Intent intent){
            String title=intent.getStringExtra("title");
            NotificationManager nm=(NotificationManager)ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26)
                nm.createNotificationChannel(new NotificationChannel("reminders","Reminders",NotificationManager.IMPORTANCE_HIGH));
            Intent open=new Intent(ctx, MainActivity.class);
            PendingIntent pi=PendingIntent.getActivity(ctx,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification n=new Notification.Builder(ctx,"reminders")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Tutor Business OS reminder")
                .setContentText(title==null?"Reminder":title)
                .setContentIntent(pi).setAutoCancel(true).build();
            try{ nm.notify((int)(System.currentTimeMillis()%100000), n); }catch(Exception ignored){}
        }
    }
    void openWhiteboard(){ openTeachingStudio(); }
    void openTeachingStudio(){
        Intent launch=getPackageManager().getLaunchIntentForPackage("com.praise.teachingstudio");
        if(launch!=null){ startActivity(launch); return; }
        new AlertDialog.Builder(this).setTitle("Teaching Studio not installed")
            .setMessage("Open the quick sketch board here, or download Teaching Studio from GitHub?")
            .setPositiveButton("Quick sketch board",(d,w)->startActivity(new Intent(this,BoardActivity.class)))
            .setNeutralButton("Download Teaching Studio",(d,w)->startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://github.com/Thetechfluencer/teaching-studio-android"))))
            .setNegativeButton("Cancel",null).show();
    }
    void exportBackup(){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("application/json"); i.putExtra(Intent.EXTRA_TITLE,"tutor-business-os-backup-"+today()+".json");
        startActivityForResult(i, 41);
    }
    void importBackup(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*"); startActivityForResult(i, 42);
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(res!=RESULT_OK||data==null||data.getData()==null) return;
        try{
            if(req==41){
                OutputStream os=getContentResolver().openOutputStream(data.getData());
                os.write(db.toString(2).getBytes(StandardCharsets.UTF_8)); os.close();
                toast("Backup exported.");
            }else if(req==42){
                byte[] b=readAll(getContentResolver().openInputStream(data.getData()));
                JSONObject n=new JSONObject(new String(b,StandardCharsets.UTF_8));
                if(!n.has("students")){ toast("That file is not a Tutor Business OS backup."); return; }
                db=n; loadKeys(); save(); render(); toast("Backup imported.");
            }
        }catch(Exception e){ toast("Failed: "+e.getMessage()); }
    }
    void loadKeys(){
        for(String k:new String[]{"students","lessons","payments","assignments","reminders"})
            if(!db.has(k)) try{db.put(k,new JSONArray());}catch(Exception ignored){}
    }

    // ---------- auto-update ----------
    void checkUpdate(boolean manual){
        new Thread(()->{
            try{
                HttpURLConnection c=(HttpURLConnection)new URL(UPDATE_URL).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                String body=new String(readAll(c.getInputStream()),StandardCharsets.UTF_8);
                JSONObject v=new JSONObject(body);
                int code=v.optInt("versionCode",VERSION_CODE);
                if(code>VERSION_CODE){
                    runOnUiThread(()->new AlertDialog.Builder(this)
                        .setTitle("Update available — v"+v.optString("versionName"))
                        .setMessage("A newer Tutor Business OS is ready. Download and install it now? Your data stays.")
                        .setPositiveButton("Update now",(d,w)->downloadUpdate(v))
                        .setNegativeButton("Later",null).show());
                }else if(manual) runOnUiThread(()->toast("You already have the latest version (v"+VERSION_NAME+")."));
            }catch(Exception e){
                if(manual) runOnUiThread(()->toast("Could not check for updates. Check internet and try again."));
            }
        }).start();
    }
    void downloadUpdate(JSONObject v){
        toast("Downloading update…");
        new Thread(()->{
            try{
                String url=v.optString("apkB64Url");
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(60000);
                String b64=new String(readAll(c.getInputStream()),StandardCharsets.UTF_8).replaceAll("\\s","");
                byte[] apk=Base64.decode(b64,Base64.DEFAULT);
                String expected=v.optString("sha256");
                if(!expected.isEmpty()){
                    byte[] h=MessageDigest.getInstance("SHA-256").digest(apk);
                    StringBuilder sb=new StringBuilder();
                    for(byte x:h) sb.append(String.format("%02x",x));
                    if(!expected.equalsIgnoreCase(sb.toString())) throw new Exception("Download check failed. Try again.");
                }
                File out=new File(getCacheDir(),"tutor-business-os-update.apk");
                FileOutputStream fos=new FileOutputStream(out); fos.write(apk); fos.close();
                Uri uri=Uri.parse("content://com.praise.tutoros.files/update.apk");
                Intent i=new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri,"application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
                runOnUiThread(()->{ try{startActivity(i);}catch(Exception e){toast("Allow install from this app in Settings, then tap Check for updates again.");} });
            }catch(Exception e){
                runOnUiThread(()->toast("Update failed: "+e.getMessage()));
            }
        }).start();
    }
    public static class FileShareProvider extends ContentProvider{
        @Override public boolean onCreate(){ return true; }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException{
            File f=new File(getContext().getCacheDir(),"tutor-business-os-update.apk");
            return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
        }
        @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o){ return null; }
        @Override public String getType(Uri u){ return "application/vnd.android.package-archive"; }
        @Override public Uri insert(Uri u,ContentValues v){ return null; }
        @Override public int delete(Uri u,String s,String[] a){ return 0; }
        @Override public int update(Uri u,ContentValues v,String s,String[] a){ return 0; }
    }

    // ---------- quick sketch whiteboard ----------
    public static class BoardActivity extends Activity{
        @Override protected void onCreate(Bundle b){
            super.onCreate(b);
            LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
            final SketchView sketch=new SketchView(this);
            LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setBackgroundColor(NAVY); bar.setPadding(8,8,8,8);
            String[] names={"Pen","Eraser","Red","Blue","Clear","Back"};
            for(String n:names){
                Button btn=new Button(this); btn.setText(n); btn.setAllCaps(false); btn.setTextColor(Color.WHITE);
                btn.setBackgroundColor(TEAL);
                btn.setOnClickListener(v->{
                    if(n.equals("Pen")){sketch.erase=false;sketch.color=Color.BLACK;}
                    else if(n.equals("Eraser")) sketch.erase=true;
                    else if(n.equals("Red")){sketch.erase=false;sketch.color=RED;}
                    else if(n.equals("Blue")){sketch.erase=false;sketch.color=NAVY;}
                    else if(n.equals("Clear")) sketch.clear();
                    else finish();
                });
                bar.addView(btn,new LinearLayout.LayoutParams(0,110,1f));
            }
            root.addView(bar);
            root.addView(sketch,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1f));
            setContentView(root);
        }
    }
    static class SketchView extends View{
        final List<float[]> lines=new ArrayList<>(); final List<Integer> colors=new ArrayList<>();
        final List<Boolean> erases=new ArrayList<>();
        float[] cur=null; int color=Color.BLACK; boolean erase=false;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        SketchView(Context c){ super(c); setBackgroundColor(Color.WHITE); paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }
        void clear(){ lines.clear(); colors.clear(); erases.clear(); invalidate(); }
        @Override public boolean onTouchEvent(MotionEvent e){
            float x=e.getX(),y=e.getY();
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                cur=new float[]{x,y}; lines.add(cur); colors.add(color); erases.add(erase);
            }else if(e.getAction()==MotionEvent.ACTION_MOVE && cur!=null){
                float[] n=Arrays.copyOf(cur,cur.length+2); n[cur.length]=x; n[cur.length+1]=y;
                lines.set(lines.size()-1,n); cur=n;
            }else if(e.getAction()==MotionEvent.ACTION_UP){ cur=null; }
            invalidate(); return true;
        }
        @Override protected void onDraw(Canvas cv){
            super.onDraw(cv);
            for(int i=0;i<lines.size();i++){
                float[] pts=lines.get(i); if(pts.length<4) continue;
                paint.setColor(erases.get(i)?Color.WHITE:colors.get(i));
                paint.setStrokeWidth(erases.get(i)?48f:6f);
                Path p=new Path(); p.moveTo(pts[0],pts[1]);
                for(int j=2;j<pts.length;j+=2) p.lineTo(pts[j],pts[j+1]);
                cv.drawPath(p,paint);
            }
        }
    }
}
