package com.boardtrace.ai;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    static final int INK=0xff102b37, MUTED=0xff506b78, TEAL=0xff007e83, BG=0xffedf3f5,
        WHITE=0xffffffff, LINE=0xffcfdee2, PALE=0xffdff3f0, WARN=0xff8c4a16;
    static final String[] TOPICS={"No power","Charging / USB-C","Liquid damage","Fan and heat","USB faults","Other"};
    static final String[][] CHECKS={
        {"Record board ID and symptoms","Document visible damage with power disconnected","Record adapter specifications","Compare documented standby observations","Record the next documented power-sequence stage"},
        {"Record charger specifications","Inspect port with power disconnected","Check documented charging requirements","Record observed charging behavior"},
        {"Disconnect external power and battery if safely accessible","Document affected areas","Record corrosion and connector condition","Arrange assessment before powering"},
        {"Record temperature symptoms","Inspect vents with power disconnected","Record fan behavior","Compare with service documentation"},
        {"Identify affected ports and devices","Inspect ports with power disconnected","Record known-good peripheral results","Compare with service documentation"},
        {"Record symptoms","Document visible condition","Record service-document observations"}
    };
    LinearLayout root, content;
    ScrollView scroll;
    String screen="bench", key="", pendingImage="", lastError="", draft="";
    String searchQuery="";
    int searchCase=-1;
    boolean web=true, busy=false;
    int selected=-1, aiCase=-1;
    BenchStore store;
    final ExecutorService executor=Executors.newSingleThreadExecutor();
    final ExecutorService mediaExecutor=Executors.newSingleThreadExecutor();
    int mediaCaseIndex=-1;
    static class Message {
        String role,text;
        String image="";
        LinkedHashMap<String,String> links;
        Message(String r,String t,LinkedHashMap<String,String> l){role=r;text=t;links=l;}
    }
    final ArrayList<Message> chat=new ArrayList<>();
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        store=new BenchStore(this);
        getWindow().setStatusBarColor(INK); getWindow().setNavigationBarColor(INK);
        bench();
    }
    int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    GradientDrawable box(int color,int radius,int stroke) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if(stroke!=0) d.setStroke(dp(1),stroke); return d;
    }
    void start(String name) {
        screen=name;
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        if(android.os.Build.VERSION.SDK_INT>=35) {
            root.setOnApplyWindowInsetsListener((v,in)->{
                android.graphics.Insets s=in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(s.left,s.top,s.right,s.bottom); return in;
            });
        }
        setContentView(root);
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(16),dp(13),dp(16),dp(10)); header.setBackgroundColor(INK); root.addView(header);
        TextView brand=txt("BOARDTRACE  /  AI",18,WHITE,true); header.addView(brand);
        TextView sub=txt("Motherboard bench workspace",12,0xffa8d9d6,false); header.addView(sub);
        LinearLayout nav=new LinearLayout(this); nav.setPadding(0,dp(10),0,0); header.addView(nav);
        navItem(nav,"Bench",name.equals("bench")||name.equals("detail")||name.equals("new"),this::bench);
        navItem(nav,"Cases",name.equals("cases"),this::cases);
        navItem(nav,"Search",name.equals("search"),this::search);
        navItem(nav,"AI chat",name.equals("ai"),this::ai);
        navItem(nav,"Settings",name.equals("settings"),this::settings);
        scroll=new ScrollView(this); scroll.setFillViewport(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16),dp(16),dp(16),dp(16)); scroll.addView(content);
    }
    TextView txt(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    void navItem(LinearLayout row,String s,boolean active,Runnable action) {
        TextView t=txt(s,13,active?INK:WHITE,true); t.setGravity(Gravity.CENTER);
        t.setPadding(0,dp(9),0,dp(9)); t.setBackground(box(active?PALE:0xff254653,9,0));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1); p.setMargins(dp(2),0,dp(2),0);
        row.addView(t,p); t.setOnClickListener(v->action.run());
    }
    void heading(String title,String sub) {
        content.addView(txt(title,25,INK,true));
        if(!sub.isEmpty()){TextView t=txt(sub,15,MUTED,false); t.setPadding(0,dp(5),0,dp(12)); content.addView(t);}
    }
    LinearLayout card() {
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14),dp(12),dp(14),dp(12)); c.setBackground(box(WHITE,14,LINE));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(10); content.addView(c,p);
        return c;
    }
    void line(LinearLayout c,String text,int size,int color,boolean bold) {
        TextView t=txt(text,size,color,bold); t.setPadding(0,dp(3),0,dp(5)); c.addView(t);
    }
    Button btn(LinearLayout c,String s,Runnable r,boolean primary) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary?WHITE:INK); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary?TEAL:PALE));
        b.setOnClickListener(v->r.run()); c.addView(b); return b;
    }
    EditText input(LinearLayout c,String hint,String value,boolean multi) {
        EditText e=new EditText(this); e.setHint(hint); e.setText(value); e.setTextSize(16);
        if(multi){e.setMinLines(2);e.setGravity(Gravity.TOP|Gravity.START);} else e.setSingleLine(true);
        c.addView(e); return e;
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void bench() {
        start("bench"); heading("Bench dashboard","Track a repair, record measurements and consult the online assistant.");
        LinearLayout free=card();free.setBackground(box(PALE,14,LINE));
        line(free,"Free repair search",19,INK,true);
        line(free,"Find similar repairs and service documentation on Google. No API key required.",14,MUTED,false);
        btn(free,"Search repair guides",this::search,true);
        LinearLayout ai=card(); ai.setBackground(box(PALE,14,LINE));
        line(ai,"Online AI assistant",19,INK,true);
        line(ai,key.isEmpty()?"Set an OpenAI API key to connect.":"API key loaded for this session.",14,MUTED,false);
        btn(ai,"Open AI chat",this::ai,true);
        LinearLayout c=card(); line(c,"Repair cases",19,INK,true);
        line(c,store.all().length()+" saved on this device",14,MUTED,false);
        btn(c,"Start guided diagnosis",()->newCase(0),true);
        btn(c,"View saved cases",this::cases,false);
        line(content,"Symptom guides",18,INK,true);
        for(int i=0;i<TOPICS.length;i++){
            final int n=i; LinearLayout item=card();
            btn(item,TOPICS[i],()->newCase(n),false);
        }
        line(content,"Visual inspection should be done with power disconnected. Consult board-specific documentation.",13,MUTED,false);
    }
    void newCase(int topic) {
        start("new"); heading("New repair case",TOPICS[topic]);
        LinearLayout c=card(); EditText board=input(c,"Board model / ID","",false);
        EditText issue=input(c,"Board issue","",true);
        EditText symptom=input(c,"Reported symptoms","",true);
        EditText diagnosis=input(c,"User diagnosis","",true);
        EditText findings=input(c,"Findings","",true);
        TextView choice=txt("Guide · "+TOPICS[topic],15,MUTED,true); c.addView(choice);
        final int[] chosen={topic};
        choice.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Choose guide").setItems(TOPICS,(d,n)->{chosen[0]=n;choice.setText("Guide · "+TOPICS[n]);}).show());
        btn(c,"Create case",()->{
            String id=board.getText().toString().trim();
            if(id.isEmpty()){board.setError("Enter a board ID");return;}
            JSONObject o=new JSONObject(); BenchStore.set(o,"board",id);
            BenchStore.set(o,"issue",issue.getText().toString());
            BenchStore.set(o,"symptom",symptom.getText().toString()); BenchStore.set(o,"topic",chosen[0]);
            BenchStore.set(o,"diagnosis",diagnosis.getText().toString());
            BenchStore.set(o,"findings",findings.getText().toString());
            BenchStore.set(o,"created",System.currentTimeMillis()); store.save(-1,o);
            selected=store.all().length()-1; detail();
        },true);
        btn(c,"Cancel",this::bench,false);
    }
    void cases() {
        start("cases"); heading("Saved cases","Stored locally on this device.");
        btn(content,"New case",()->newCase(0),true);
        if(store.all().length()==0) line(content,"No cases yet.",15,MUTED,false);
        for(int i=store.all().length()-1;i>=0;i--){
            JSONObject o=store.get(i); if(o==null)continue;
            final int n=i; LinearLayout c=card(); line(c,o.optString("board","Board"),18,INK,true);
            line(c,o.optString("issue",""),14,INK,false);
            line(c,o.optString("symptom",""),14,MUTED,false);
            btn(c,"Open case",()->{selected=n;detail();},false);
        }
    }
    void persist(){if(selected>=0 && store.get(selected)!=null)store.save(selected,store.get(selected));}
    void detail() {
        JSONObject o=store.get(selected); if(o==null){cases();return;}
        int topic=Math.max(0,Math.min(TOPICS.length-1,o.optInt("topic",5)));
        start("detail"); heading(o.optString("board","Board"),TOPICS[topic]+" · "+o.optString("symptom",""));
        LinearLayout summary=card();line(summary,"Case details",18,INK,true);
        line(summary,"Board issue · "+o.optString("issue",""),15,INK,false);
        line(summary,"Symptoms · "+o.optString("symptom",""),15,INK,false);
        line(summary,"User diagnosis · "+o.optString("diagnosis",""),15,INK,false);
        line(summary,"Findings · "+o.optString("findings",""),15,INK,false);
        btn(summary,"Edit case details",()->editCase(o),false);
        btn(summary,"Find repair guides on Google",()->{
            searchCase=selected;searchQuery=repairQuery(o,"Common faults and repair findings");search();
        },true);
        mediaCard(o);
        LinearLayout c=card(); line(c,"Guided checks",18,INK,true);
        JSONArray states=BenchStore.list(o,"checks");
        for(int i=0;i<CHECKS[topic].length;i++){
            final int n=i;
            btn(c,states.optString(i,"Pending")+" · "+CHECKS[topic][i],()->
                new AlertDialog.Builder(this).setTitle("Check status")
                    .setItems(new String[]{"Pending","Done","Needs review","Skipped"},(d,j)->{
                        try{states.put(n,new String[]{"Pending","Done","Needs review","Skipped"}[j]);persist();detail();}
                        catch(Exception e){toast("Could not save");}
                    }).show(),false);
        }
        LinearLayout m=card(); line(m,"Measurements",18,INK,true);
        JSONArray values=BenchStore.list(o,"measurements");
        for(int i=0;i<values.length();i++){
            JSONObject v=values.optJSONObject(i); final int n=i;
            if(v!=null)btn(m,v.optString("point")+"  ·  "+v.optString("value")+" "+v.optString("unit")+"  ·  "+v.optString("assessment"),()->
                new AlertDialog.Builder(this).setTitle("Measurement")
                    .setMessage("Remove this measurement?")
                    .setPositiveButton("Remove",(d,w)->{values.remove(n);persist();detail();})
                    .setNegativeButton("Cancel",null).show(),false);
        }
        btn(m,"Add measurement",this::measurement,true);
        LinearLayout notes=card(); line(notes,"Bench notes",18,INK,true);
        line(notes,o.optString("notes","No notes yet."),15,MUTED,false);
        btn(notes,"Edit notes",()->{
            LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(16),0,dp(16),0);
            EditText e=input(form,"Notes and outcome",o.optString("notes",""),true);
            new AlertDialog.Builder(this).setTitle("Repair notes").setView(form)
                .setPositiveButton("Save",(d,w)->{BenchStore.set(o,"notes",e.getText().toString());persist();detail();})
                .setNegativeButton("Cancel",null).show();
        },false);
        btn(notes,"Ask AI about this case",()->{if(busy){toast("Wait for the current AI request");return;}if(aiCase!=selected){chat.clear();lastError="";}aiCase=selected;ai();},true);
        btn(notes,"Share report",()->share(o),false);
        btn(notes,"Delete case",()->new AlertDialog.Builder(this).setTitle("Delete this case?")
            .setMessage("This removes the case and its measurements from this device.")
            .setPositiveButton("Delete",(d,w)->{
                if(busy){toast("Wait for the current AI request");return;}
                CaseMedia.deleteAll(this,BenchStore.list(o,"media"));
                store.remove(selected);selected=-1;aiCase=-1;searchCase=-1;searchQuery="";chat.clear();cases();
            }).setNegativeButton("Cancel",null).show(),false);
        btn(content,"Back to cases",this::cases,false);
    }
    void editCase(JSONObject o) {
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16),0,dp(16),0);
        EditText board=input(form,"Board ID",o.optString("board"),false);
        EditText issue=input(form,"Board issue",o.optString("issue"),true);
        EditText symptom=input(form,"Symptoms",o.optString("symptom"),true);
        EditText diagnosis=input(form,"User diagnosis",o.optString("diagnosis"),true);
        EditText findings=input(form,"Findings",o.optString("findings"),true);
        ScrollView formScroll=new ScrollView(this);formScroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Edit case").setView(formScroll)
            .setPositiveButton("Save",null).setNeutralButton("Save & attach",null)
            .setNegativeButton("Cancel",null).create();
        Runnable save=()->{
            String id=board.getText().toString().trim();
            if(id.isEmpty()){board.setError("Enter a board ID");return;}
            BenchStore.set(o,"board",id);BenchStore.set(o,"symptom",symptom.getText().toString());
            BenchStore.set(o,"issue",issue.getText().toString());
            BenchStore.set(o,"diagnosis",diagnosis.getText().toString());
            BenchStore.set(o,"findings",findings.getText().toString());
            persist();dialog.dismiss();detail();
        };
        dialog.setOnShowListener(d->{
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->save.run());
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
                if(board.getText().toString().trim().isEmpty()){board.setError("Enter a board ID");return;}
                save.run();attachMedia();
            });
        });dialog.show();
    }
    void mediaCard(JSONObject o) {
        LinearLayout c=card();line(c,"Photos & videos",18,INK,true);
        JSONArray media=BenchStore.list(o,"media");
        if(media.length()==0)line(c,"No attachments yet.",14,MUTED,false);
        for(int i=0;i<media.length();i++) {
            final int n=i;JSONObject m=media.optJSONObject(i);if(m==null)continue;
            btn(c,m.optString("name","Attachment"),()->mediaOptions(o,n,m),false);
        }
        btn(c,"Attach photo / video",this::attachMedia,true);
    }
    void attachMedia() {
        if(store.get(selected)==null)return;
        mediaCaseIndex=selected;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"});
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        try{startActivityForResult(i,43);}catch(Exception e){toast("No file picker available");}
    }
    void mediaOptions(JSONObject o,int index,JSONObject m) {
        new AlertDialog.Builder(this).setTitle(m.optString("name","Attachment"))
            .setItems(new String[]{"View","Remove"},(d,n)->{
                if(n==0){viewMedia(m);return;}
                new AlertDialog.Builder(this).setTitle("Remove attachment?")
                    .setPositiveButton("Remove",(a,w)->{
                        CaseMedia.delete(this,m);BenchStore.list(o,"media").remove(index);persist();detail();
                    }).setNegativeButton("Cancel",null).show();
            }).setNegativeButton("Cancel",null).show();
    }
    void viewMedia(JSONObject m) {
        File f=CaseMedia.file(this,m);
        if(f==null||!f.exists()){toast("Attachment not found");return;}
        start("media");heading(m.optString("name","Attachment"),"Case attachment");
        if(m.optString("mime").startsWith("video/")) {
            VideoView video=new VideoView(this);
            content.addView(video,new LinearLayout.LayoutParams(-1,dp(280)));
            MediaController controller=new MediaController(this);controller.setAnchorView(video);
            video.setMediaController(controller);video.setVideoPath(f.getAbsolutePath());
            btn(content,"Play video",video::start,true);
        } else {
            Bitmap bitmap=CaseMedia.image(f);
            if(bitmap==null){line(content,"This image format could not be previewed.",15,MUTED,false);}
            else {
                ImageView view=new ImageView(this);view.setAdjustViewBounds(true);
                view.setImageBitmap(bitmap);content.addView(view);
                btn(content,"Ask AI about this photo",()->{
                    if(busy){toast("Wait for the current AI request");return;}
                    if(aiCase!=selected){chat.clear();lastError="";}aiCase=selected;
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    bitmap.compress(Bitmap.CompressFormat.JPEG,80,bytes);
                    pendingImage="data:image/jpeg;base64,"+android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
                    ai();
                },true);
            }
        }
        btn(content,"Back to case",this::detail,false);
    }
    void receiveMedia(Intent data) {
        final int index=mediaCaseIndex;mediaCaseIndex=-1;
        final JSONObject record=store.get(index);if(record==null)return;
        ArrayList<Uri> uris=new ArrayList<>();
        if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++){
            Uri u=data.getClipData().getItemAt(i).getUri();if(u!=null)uris.add(u);
        }
        else if(data.getData()!=null)uris.add(data.getData());
        if(uris.isEmpty())return;
        toast("Copying attachments…");
        mediaExecutor.execute(()->{
            ArrayList<JSONObject> copied=new ArrayList<>();int failures=0;
            for(Uri u:uris)try{copied.add(CaseMedia.copy(getApplicationContext(),u));}catch(Exception e){failures++;}
            final int failed=failures;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||store.get(index)!=record){
                    for(JSONObject m:copied)CaseMedia.delete(this,m);return;
                }
                JSONArray a=BenchStore.list(record,"media");for(JSONObject m:copied)a.put(m);
                store.save(index,record);
                toast(failed==0?"Attachments saved":"Some attachments could not be copied");
                if(screen.equals("detail")&&selected==index)detail();
            });
        });
    }
    void measurement() {
        JSONObject o=store.get(selected); if(o==null)return;
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(16),0,dp(16),0);
        EditText point=input(form,"Test point / rail","",false), value=input(form,"Measured value","",false),
            unit=input(form,"Unit","V",false), low=input(form,"Expected minimum (optional)","",false),
            high=input(form,"Expected maximum (optional)","",false);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Record measurement").setView(form)
            .setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                String p=point.getText().toString().trim(), l=low.getText().toString().trim(), h=high.getText().toString().trim();
                double x=Double.parseDouble(value.getText().toString());
                if(p.isEmpty()||!Double.isFinite(x)||l.isEmpty()!=h.isEmpty())throw new NumberFormatException();
                String assessment="No range supplied";
                if(!l.isEmpty()){
                    double a=Double.parseDouble(l), b=Double.parseDouble(h);
                    if(!Double.isFinite(a)||!Double.isFinite(b)||a>b)throw new NumberFormatException();
                    assessment=x>=a&&x<=b?"Within entered range":"Outside entered range";
                }
                JSONObject m=new JSONObject();BenchStore.set(m,"point",p);BenchStore.set(m,"value",value.getText().toString());
                BenchStore.set(m,"unit",unit.getText().toString());BenchStore.set(m,"min",l);BenchStore.set(m,"max",h);
                BenchStore.set(m,"assessment",assessment);BenchStore.list(o,"measurements").put(m);
                persist();dialog.dismiss();detail();
            }catch(NumberFormatException e){toast("Enter a point, numeric value and both limits or neither.");}
        })); dialog.show();
    }
    void share(JSONObject o) {
        StringBuilder s=new StringBuilder("BoardTrace report\nBoard: "+o.optString("board")+"\nSymptoms: "+o.optString("symptom")+"\n");
        s.append("Board issue: ").append(o.optString("issue")).append("\n");
        s.append("User diagnosis: ").append(o.optString("diagnosis")).append("\n");
        s.append("Findings: ").append(o.optString("findings")).append("\n");
        JSONArray a=BenchStore.list(o,"measurements");
        int topic=o.optInt("topic",5);
        if(topic>=0 && topic<CHECKS.length) {
            s.append("Guide: ").append(TOPICS[topic]).append("\n");
            JSONArray checks=BenchStore.list(o,"checks");
            for(int n=0;n<CHECKS[topic].length;n++)s.append(checks.optString(n,"Pending")).append(" · ").append(CHECKS[topic][n]).append("\n");
        }
        for(int i=0;i<a.length();i++){JSONObject m=a.optJSONObject(i);if(m!=null)s.append(m.optString("point")).append(" ").append(m.optString("value")).append(" ").append(m.optString("unit")).append(" ").append(m.optString("assessment")).append("\n");}
        s.append("Notes: ").append(o.optString("notes",""));
        Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,s.toString());
        startActivity(Intent.createChooser(i,"Share repair report"));
    }
    void settings() {
        start("settings"); heading("AI settings","Connect your OpenAI API account for online assistance.");
        LinearLayout c=card();line(c,key.isEmpty()?"API key not loaded":"API key loaded for this session",17,INK,true);
        line(c,"The key stays in memory until the app closes. Requests go directly to OpenAI and may incur charges.",14,MUTED,false);
        btn(c,"Enter API key",this::keyDialog,true);
        if(!key.isEmpty())btn(c,"Clear key",()->{key="";toast("Key cleared");settings();},false);
        LinearLayout m=card(); EditText model=input(m,"Model ID",store.model(),false);
        btn(m,"Save model",()->{String v=model.getText().toString().trim();if(!v.isEmpty()){store.model(v);toast("Model saved");}},true);
        line(m,"Use a model available to your API account that supports Responses, images and web search.",14,MUTED,false);
        btn(m,"Open API key page",()->openUrl("https://platform.openai.com/api-keys"),false);
    }
    void keyDialog() {
        LinearLayout form=new LinearLayout(this);form.setPadding(dp(16),0,dp(16),0);
        EditText e=input(form,"OpenAI API key","",false);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("Enter API key")
            .setMessage("The key is held only for this app session. API usage is billed by OpenAI.")
            .setView(form).setPositiveButton("Use key",(d,w)->{key=e.getText().toString().trim();toast(key.isEmpty()?"No key entered":"Key loaded");if(screen.equals("settings"))settings();else ai();})
            .setNegativeButton("Cancel",null).show();
    }
    void openUrl(String url) {
        if(!(url.startsWith("https://")||url.startsWith("http://")))return;
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("No browser available");}
    }
    String repairQuery(JSONObject o,String topic) {
        if(o==null)return "";
        String query=(o.optString("board","")+" "+o.optString("issue","")+" "+
            o.optString("symptom","")+" "+topic).trim().replaceAll("\\s+"," ");
        return query.length()>350?query.substring(0,350):query;
    }
    void search() {
        start("search");heading("Free repair search","Search Google for board-specific repair information. No AI key is needed.");
        LinearLayout c=card();line(c,"Search terms",18,INK,true);
        if(searchCase>=0 && store.get(searchCase)!=null)
            line(c,"Case · "+store.get(searchCase).optString("board"),14,TEAL,true);
        btn(c,"Choose saved case",()->{
            JSONArray a=store.all();
            if(a.length()==0){toast("Create a case first");return;}
            String[] names=new String[a.length()];
            for(int i=0;i<a.length();i++)names[i]=store.get(i)==null?"Case":store.get(i).optString("board","Case");
            new AlertDialog.Builder(this).setTitle("Use a repair case").setItems(names,(d,n)->{
                searchCase=n;searchQuery=repairQuery(store.get(n),"Common faults and repair findings");search();
            }).setNegativeButton("Cancel",null).show();
        },false);
        EditText query=input(c,"Board model, issue or symptom",searchQuery,true);
        query.setMinLines(2);
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){searchQuery=s.toString();}
            public void afterTextChanged(android.text.Editable e){}
        });
        line(c,"Review the terms before opening Google. Only the search text is sent.",13,MUTED,false);
        btn(c,"Search Google",()->{
            String q=query.getText().toString().trim();
            if(q.isEmpty()){query.setError("Enter search terms");return;}
            Uri url=new Uri.Builder().scheme("https").authority("www.google.com")
                .path("/search").appendQueryParameter("q",q).build();
            openUrl(url.toString());
        },true);
        LinearLayout suggestions=card();line(suggestions,"Suggested searches",18,INK,true);
        String[] topics={"Common faults and repair findings","Similar motherboard repairs",
            "Service manual schematic","Component datasheet reference"};
        for(String topic:topics)btn(suggestions,topic,()->{
            JSONObject o=store.get(searchCase);
            if(o!=null)searchQuery=repairQuery(o,topic);
            else {
                String base=query.getText().toString().trim();
                searchQuery=base.isEmpty()?topic:base+" "+topic;
            }
            search();
        },false);
        btn(suggestions,"Clear search",()->{searchCase=-1;searchQuery="";search();},false);
    }
    void ai() {
        start("ai"); heading("AI bench assistant","Online answers may be wrong. Verify board-specific details against documentation.");
        LinearLayout controls=card();
        line(controls,key.isEmpty()?"Connection needed":"Connected key · "+store.model(),14,key.isEmpty()?WARN:TEAL,true);
        if(key.isEmpty())btn(controls,"Enter API key",this::keyDialog,true);
        Switch search=new Switch(this);search.setText("Allow web search");search.setChecked(web);
        search.setOnCheckedChangeListener((b,v)->web=v);controls.addView(search);
        if(aiCase>=0 && store.get(aiCase)!=null) {
            line(controls,"Case attached · "+store.get(aiCase).optString("board"),14,TEAL,true);
            btn(controls,"Detach case",()->{if(busy){toast("Wait for the current AI request");return;}aiCase=-1;chat.clear();lastError="";ai();},false);
        } else {
            btn(controls,"Attach saved case",this::attachCase,false);
        }
        for(Message m:chat) {
            LinearLayout c=card(); if(m.role.equals("user"))c.setBackground(box(PALE,14,LINE));
            line(c,m.role.equals("user")?"You":"BoardTrace AI",14,TEAL,true);
            line(c,m.text,16,INK,false);
            if(m.links!=null)for(Map.Entry<String,String> link:m.links.entrySet()){
                String url=link.getKey();TextView t=txt("↗ "+link.getValue(),14,TEAL,true);
                t.setPadding(0,dp(6),0,dp(4));c.addView(t);t.setOnClickListener(v->openUrl(url));
            }
        }
        if(busy)line(content,"Searching and preparing an answer…",15,TEAL,true);
        if(!lastError.isEmpty())line(content,lastError,14,WARN,true);
        if(pendingImage.length()>0)line(content,"Photo attached to next message",14,TEAL,true);
        LinearLayout composer=new LinearLayout(this);composer.setOrientation(LinearLayout.VERTICAL);
        composer.setBackgroundColor(WHITE);composer.setPadding(dp(12),dp(6),dp(12),dp(8));root.addView(composer);
        EditText prompt=input(composer,"Ask about a board or measurement",draft,true);
        prompt.setMinLines(1);prompt.setMaxLines(4);
        prompt.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){draft=s.toString();}
            public void afterTextChanged(android.text.Editable e){}
        });
        LinearLayout actions=new LinearLayout(this);composer.addView(actions);
        Button photo=btn(actions,pendingImage.isEmpty()?"Photo":"Remove photo",()->{
            if(!pendingImage.isEmpty()){pendingImage="";draft=prompt.getText().toString();ai();}
            else {Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,42);}
        },false);
        Button clear=btn(actions,"Clear",()->new AlertDialog.Builder(this).setTitle("Clear chat?")
            .setMessage("This clears the current session conversation.").setPositiveButton("Clear",(d,w)->{
                chat.clear();lastError="";pendingImage="";draft="";ai();
            }).setNegativeButton("Cancel",null).show(),false);
        Button send=btn(actions,"Send",()->send(prompt.getText().toString()),true);
        for(Button b:new Button[]{photo,clear,send}) {b.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));b.setEnabled(!busy);}
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    void attachCase() {
        if(busy){toast("Wait for the current AI request");return;}
        JSONArray a=store.all();
        if(a.length()==0){toast("Create a case first");return;}
        String[] names=new String[a.length()];for(int i=0;i<a.length();i++)names[i]=store.get(i)==null?"Case":store.get(i).optString("board","Case");
        new AlertDialog.Builder(this).setTitle("Attach case to AI chat").setItems(names,(d,n)->{
            aiCase=n;chat.clear();lastError="";ai();
        }).setNegativeButton("Cancel",null).show();
    }
    void send(String question) {
        String q=question.trim();if(busy)return;
        if(key.isEmpty()){keyDialog();return;}
        if(q.isEmpty() && pendingImage.isEmpty())return;
        if(q.isEmpty())q="Describe the visible board features and identify uncertainties.";
        String image=pendingImage, apiKey=key, model=store.model();
        boolean search=web; JSONArray input=new JSONArray();
        if(aiCase>=0 && store.get(aiCase)!=null) {
            JSONObject context=new JSONObject();
            BenchStore.set(context,"role","user");
            BenchStore.set(context,"content","Repair case context, supplied by the technician: "+store.get(aiCase).toString());
            input.put(context);
        }
        int first=Math.max(0,chat.size()-10);
        int lastPhoto=-1;
        if(image.isEmpty())for(int i=first;i<chat.size();i++)if(!chat.get(i).image.isEmpty())lastPhoto=i;
        for(int i=first;i<chat.size();i++){
            Message m=chat.get(i);JSONObject item=new JSONObject();
            BenchStore.set(item,"role",m.role);
            if(i==lastPhoto){
                JSONArray parts=new JSONArray();JSONObject text=new JSONObject(), photo=new JSONObject();
                BenchStore.set(text,"type","input_text");BenchStore.set(text,"text",m.text);parts.put(text);
                BenchStore.set(photo,"type","input_image");BenchStore.set(photo,"image_url",m.image);parts.put(photo);
                BenchStore.set(item,"content",parts);
            }else BenchStore.set(item,"content",m.text);
            input.put(item);
        }
        JSONObject item=new JSONObject();BenchStore.set(item,"role","user");
        JSONArray parts=new JSONArray();JSONObject text=new JSONObject();BenchStore.set(text,"type","input_text");BenchStore.set(text,"text",q);parts.put(text);
        if(!image.isEmpty()){JSONObject photo=new JSONObject();BenchStore.set(photo,"type","input_image");BenchStore.set(photo,"image_url",image);parts.put(photo);}
        BenchStore.set(item,"content",parts);input.put(item);
        Message user=new Message("user",q+(image.isEmpty()?"":" [photo attached]"),null);
        user.image=image;chat.add(user);
        pendingImage="";draft="";lastError="";busy=true;ai();
        executor.execute(()->{
            try{
                AiClient.Answer answer=AiClient.ask(apiKey,model,input,search);
                runOnUiThread(()->{busy=false;chat.add(new Message("assistant",answer.text,answer.sources));if(screen.equals("ai"))ai();});
            }catch(Exception e){
                String error=e.getMessage()==null?"Connection failed":e.getMessage();
                runOnUiThread(()->{busy=false;lastError="Request failed: "+error;if(screen.equals("ai"))ai();else toast("AI request failed");});
            }
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==43){if(result==RESULT_OK&&data!=null)receiveMedia(data);else mediaCaseIndex=-1;return;}
        if(request!=42||result!=RESULT_OK||data==null||data.getData()==null)return;
        try {
            Uri uri=data.getData();BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,bounds);}
            if(bounds.outWidth<=0||bounds.outHeight<=0)throw new Exception();
            int sample=1;while(bounds.outWidth/sample>1600||bounds.outHeight/sample>1600)sample*=2;
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;
            Bitmap bitmap;try(InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,opts);}
            if(bitmap==null)throw new Exception();
            ByteArrayOutputStream out=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.JPEG,80,out);bitmap.recycle();
            pendingImage="data:image/jpeg;base64,"+android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
            if(screen.equals("ai"))ai();
        }catch(Exception e){toast("Could not read that image");}
    }
    @Override public void onBackPressed() {
        if(screen.equals("media"))detail();
        else if(screen.equals("detail"))cases();
        else if(!screen.equals("bench"))bench();
        else super.onBackPressed();
    }
    @Override protected void onDestroy(){executor.shutdownNow();mediaExecutor.shutdownNow();super.onDestroy();}
}
