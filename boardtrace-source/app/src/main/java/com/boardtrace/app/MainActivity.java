package com.boardtrace.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    LinearLayout body;
    final String[] topics = {"No power", "Charging / USB-C", "Liquid damage", "Fan and heat", "USB device faults", "Component reference"};
    final String[] guides = {
        "Record the board model and reported symptoms. Inspect connectors and visible damage with power disconnected. Record observations and compare measurements with the board documentation.",
        "Record adapter specifications and connector condition. Check the manufacturer's charging requirements. USB-C power negotiation varies by design. Stop if connectors are damaged or hot.",
        "Disconnect external power and the battery if safely accessible. Document corrosion and affected areas. Avoid powering the board until it has been assessed.",
        "Record fan behavior and temperature symptoms. Inspect vents and connectors with power disconnected. Refer to the service manual for fan pin assignments.",
        "Record which ports and devices are affected. Inspect ports for debris or damage with power disconnected. Compare with a known-good peripheral.",
        "Use the schematic and component datasheet to confirm pin assignments. Switching regulators, MOSFETs, controllers and flash devices vary by board. Record the part marking and reference designator."
    };
    @Override public void onCreate(Bundle state) { super.onCreate(state); home(); }
    void page(String title) {
        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(18 * getResources().getDisplayMetrics().density);
        body.setPadding(p,p,p,p);
        scroll.addView(body);
        setContentView(scroll);
        TextView h = new TextView(this);
        h.setText(title); h.setTextSize(26); h.setPadding(0,0,0,20); body.addView(h);
    }
    void label(String s) {
        TextView v = new TextView(this); v.setText(s); v.setTextSize(16);
        v.setPadding(0,8,0,12); body.addView(v);
    }
    void button(String s, Runnable action) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false);
        b.setOnClickListener(v -> action.run()); body.addView(b);
    }
    void home() {
        page("BoardTrace");
        label("Offline motherboard bench notebook");
        button("New repair note", () -> note(null, -1));
        button("Saved repairs", this::saved);
        label("Diagnostic references");
        for (int i=0; i<topics.length; i++) {
            final int n=i; button(topics[i], () -> guide(n));
        }
    }
    void guide(int n) {
        page(topics[n]); label(guides[n]);
        label("Use appropriate ESD precautions. Follow the board service documentation and equipment ratings.");
        button("Record observations", () -> note(null,-1));
        button("Home", this::home);
    }
    JSONArray records() {
        try { return new JSONArray(getSharedPreferences("bench",0).getString("records","[]")); }
        catch(Exception e) { return new JSONArray(); }
    }
    void saved() {
        page("Saved repairs"); JSONArray a=records();
        if(a.length()==0) label("No repair notes yet.");
        for(int i=0;i<a.length();i++) {
            final int n=i; JSONObject o=a.optJSONObject(i);
            button(o.optString("board","Untitled"), () -> note(records().optJSONObject(n),n));
        }
        button("Home",this::home);
    }
    EditText field(String hint, String value, boolean multiline) {
        EditText e=new EditText(this); e.setHint(hint); e.setText(value);
        if(!multiline) e.setSingleLine(true);
        else { e.setMinLines(4); e.setGravity(48); }
        body.addView(e); return e;
    }
    void note(JSONObject old, int index) {
        page(index<0?"New repair note":"Edit repair note");
        EditText board=field("Board model / ID",old==null?"":old.optString("board"),false);
        EditText symptom=field("Symptoms",old==null?"":old.optString("symptom"),true);
        EditText measure=field("Measurements and observations",old==null?"":old.optString("measure"),true);
        EditText result=field("Repair outcome / next steps",old==null?"":old.optString("result"),true);
        button("Save note", () -> {
            if(board.getText().toString().trim().isEmpty()) { board.setError("Enter a board ID"); return; }
            try {
                JSONObject o=new JSONObject();
                o.put("board",board.getText().toString()); o.put("symptom",symptom.getText().toString());
                o.put("measure",measure.getText().toString()); o.put("result",result.getText().toString());
                JSONArray a=records(); if(index<0) a.put(o); else a.put(index,o);
                getSharedPreferences("bench",0).edit().putString("records",a.toString()).apply();
                saved();
            } catch(Exception e) { Toast.makeText(this,"Could not save note",0).show(); }
        });
        if(old!=null) {
            button("Share report", () -> {
                Intent i=new Intent(Intent.ACTION_SEND); i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT,"Board: "+board.getText()+"\nSymptoms: "+symptom.getText()+"\nObservations: "+measure.getText()+"\nOutcome: "+result.getText());
                startActivity(Intent.createChooser(i,"Share repair report"));
            });
        }
        button("Home",this::home);
    }
}
