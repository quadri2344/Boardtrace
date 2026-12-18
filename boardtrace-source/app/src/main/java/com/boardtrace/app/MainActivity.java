package com.boardtrace.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

public class MainActivity extends Activity {
    LinearLayout body;
    JSONArray cases;
    JSONObject current;
    int selected = -1;
    final String[] topics = {"No power", "Charging / USB-C", "Liquid damage", "Fan and heat", "USB device faults"};
    final String[][] checks = {
        {"Record board ID and reported symptoms", "Document visible connector or board damage with power disconnected", "Record adapter specifications and service-manual requirements", "Record documented standby-rail observations", "Record the next documented power-sequence stage"},
        {"Record charger model and advertised ratings", "Inspect the port with power disconnected", "Record the board's documented charging requirements", "Record observed charging behavior and any available measurements"},
        {"Disconnect external power and battery if safely accessible", "Document affected areas and corrosion", "Record affected connectors and components", "Arrange assessment before powering the board"},
        {"Record temperature symptoms and workload", "Inspect vents and fan connector with power disconnected", "Record fan behavior", "Compare observations with service documentation"},
        {"Identify affected ports and devices", "Inspect ports with power disconnected", "Record results with a known-good peripheral", "Record relevant service-manual observations"}
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try { cases = new JSONArray(getSharedPreferences("bench",0).getString("records","[]")); }
        catch(Exception e) { cases = new JSONArray(); }
        home();
    }
    void page(String title) {
        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(18*getResources().getDisplayMetrics().density);
        body.setPadding(p,p,p,p); scroll.addView(body); setContentView(scroll);
        TextView h=new TextView(this); h.setText(title); h.setTextSize(26); h.setPadding(0,0,0,20); body.addView(h);
    }
    void label(String s) {
        TextView t=new TextView(this); t.setTextSize(16); t.setText(s); t.setPadding(0,8,0,12); body.addView(t);
    }
    void button(String s, Runnable r) {
        Button b=new Button(this); b.setAllCaps(false); b.setText(s); b.setOnClickListener(v->r.run()); body.addView(b);
    }
    EditText field(String hint, String value, boolean multi) {
        EditText e=new EditText(this); e.setHint(hint); e.setText(value);
        if(multi) { e.setMinLines(3); e.setGravity(Gravity.TOP); } else e.setSingleLine(true);
        body.addView(e); return e;
    }
    JSONObject object() { return new JSONObject(); }
    void put(JSONObject o,String k,Object v) {
        try { o.put(k,v); } catch(Exception e) { Toast.makeText(this,"Unable to update record",0).show(); }
    }
    JSONArray array(JSONObject o,String key) {
        JSONArray a=o.optJSONArray(key);
        if(a==null) { a=new JSONArray(); put(o,key,a); }
        return a;
    }
    void persist() {
        if(selected<0) { cases.put(current); selected=cases.length()-1; }
        else try { cases.put(selected,current); } catch(Exception ignored) {}
        getSharedPreferences("bench",0).edit().putString("records",cases.toString()).apply();
    }
    void home() {
        page("BoardTrace");
        label("Motherboard bench workspace");
        button("Start guided diagnosis",this::choose);
        button("Saved repairs",this::saved);
        button("New bench note",()->newCase(-1));
        label("Keep power disconnected for visual inspection. Use board-specific documentation and appropriate equipment.");
    }
    void choose() {
        page("Choose a symptom");
        for(int i=0;i<topics.length;i++) { final int n=i; button(topics[i],()->newCase(n)); }
        button("Home",this::home);
    }
    void newCase(int topic) {
        page(topic<0?"New bench note":topics[topic]);
        EditText board=field("Board model / ID","",false);
        EditText symptom=field("Reported symptoms","",true);
        button("Start and save",()->{
            String id=board.getText().toString().trim();
            if(id.isEmpty()) { board.setError("Enter a board ID"); return; }
            current=object(); selected=-1;
            put(current,"board",id); put(current,"symptom",symptom.getText().toString());
            put(current,"topic",topic); persist(); detail();
        });
        button("Back",this::home);
    }
    void saved() {
        page("Saved repairs");
        if(cases.length()==0) label("No saved cases yet.");
        for(int i=0;i<cases.length();i++) {
            final int n=i; JSONObject o=cases.optJSONObject(i);
            if(o!=null) button(o.optString("board","Untitled"),()->{selected=n; current=cases.optJSONObject(n); detail();});
        }
        button("Home",this::home);
    }
    void detail() {
        page(current.optString("board","Repair"));
        label("Symptoms: "+current.optString("symptom"));
        int topic=current.optInt("topic",-1);
        if(topic>=0 && topic<checks.length) {
            label("Guided checklist");
            JSONArray states=array(current,"checks");
            for(int i=0;i<checks[topic].length;i++) {
                final int n=i;
                String state=states.optString(i,"Pending");
                button(state+" · "+checks[topic][i],()->chooseState(n));
            }
        }
        label("Measurements");
        JSONArray measurements=array(current,"measurements");
        for(int i=0;i<measurements.length();i++) {
            JSONObject m=measurements.optJSONObject(i);
            if(m!=null) label(m.optString("point")+"  "+m.optString("value")+" "+m.optString("unit")+" · "+m.optString("assessment"));
        }
        button("Add measurement",this::measurement);
        label("Outcome: "+current.optString("result",""));
        button("Edit outcome / notes",this::outcome);
        button("Share report",this::share);
        button("Saved repairs",this::saved);
        button("Home",this::home);
    }
    void chooseState(int n) {
        String[] options={"Pending","Done","Needs review","Skipped"};
        new AlertDialog.Builder(this).setTitle("Check status").setItems(options,(d,which)->{
            try { array(current,"checks").put(n,options[which]); persist(); detail(); }
            catch(Exception e) { Toast.makeText(this,"Could not save",0).show(); }
        }).setNegativeButton("Cancel",null).show();
    }
    void measurement() {
        page("Add measurement");
        label("Use values and limits from the board documentation. Leave limits blank if unknown.");
        EditText point=field("Test point / rail","",false);
        EditText value=field("Measured value","",false);
        EditText unit=field("Unit (V, ohm, etc.)","V",false);
        EditText low=field("Expected minimum (optional)","",false);
        EditText high=field("Expected maximum (optional)","",false);
        button("Save measurement",()->{
            if(point.getText().toString().trim().isEmpty()) { point.setError("Enter a test point"); return; }
            try {
                double v=Double.parseDouble(value.getText().toString());
                if(!Double.isFinite(v)) throw new NumberFormatException();
                String l=low.getText().toString().trim(), h=high.getText().toString().trim();
                if(l.isEmpty()!=h.isEmpty()) { Toast.makeText(this,"Enter both limits or leave both blank",0).show(); return; }
                String assessment="No limits supplied";
                if(!l.isEmpty()) {
                    double min=Double.parseDouble(l), max=Double.parseDouble(h);
                    if(!Double.isFinite(min)||!Double.isFinite(max)||min>max) throw new NumberFormatException();
                    assessment=(v>=min && v<=max)?"Within entered range":"Outside entered range";
                }
                JSONObject m=object(); put(m,"point",point.getText().toString()); put(m,"value",value.getText().toString());
                put(m,"unit",unit.getText().toString()); put(m,"min",l); put(m,"max",h); put(m,"assessment",assessment);
                array(current,"measurements").put(m); persist(); detail();
            } catch(NumberFormatException e) { Toast.makeText(this,"Enter valid numeric values and ordered limits",0).show(); }
        });
        button("Cancel",this::detail);
    }
    void outcome() {
        page("Repair outcome");
        EditText e=field("Observations, outcome and next steps",current.optString("result",""),true);
        button("Save",()->{put(current,"result",e.getText().toString()); persist(); detail();});
        button("Cancel",this::detail);
    }
    void share() {
        StringBuilder s=new StringBuilder("BoardTrace repair report\nBoard: "+current.optString("board")+"\nSymptoms: "+current.optString("symptom")+"\n");
        int topic=current.optInt("topic",-1);
        if(topic>=0 && topic<checks.length) {
            s.append("Diagnosis: ").append(topics[topic]).append("\n");
            JSONArray a=array(current,"checks");
            for(int i=0;i<checks[topic].length;i++) s.append(a.optString(i,"Pending")).append(" - ").append(checks[topic][i]).append("\n");
        }
        JSONArray a=array(current,"measurements");
        for(int i=0;i<a.length();i++) {
            JSONObject m=a.optJSONObject(i); if(m!=null) s.append(m.optString("point")).append(": ").append(m.optString("value")).append(" ").append(m.optString("unit")).append(" (").append(m.optString("assessment")).append(")\n");
        }
        s.append("Outcome: ").append(current.optString("result",""));
        Intent i=new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT,s.toString());
        startActivity(Intent.createChooser(i,"Share repair report"));
    }
}
