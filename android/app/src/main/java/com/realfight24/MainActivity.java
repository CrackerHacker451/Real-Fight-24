package com.realfight24;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import org.json.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.concurrent.*;

public class MainActivity extends ComponentActivity {
    static final int INK=0xff0b0b12,LIME=0xffceff59,PURPLE=0xffc0aaff,PANEL=0xff242231;
    final Handler handler=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final String[] icons={"◆","●","▲","✚"};
    LinearLayout panel,keys;
    TextView head,event,stats,players,rule,guide;
    EditText name,host,code;
    Button tag,repair,start,show;
    PreviewView preview;
    FrameLayout frame;
    ProcessCameraProvider provider;
    JSONObject state;
    JSONArray answer=new JSONArray();
    String endpoint,previous="";
    int generation,score,lastBadge;
    long finish;
    boolean foreground,busy,solo,active,scanning;

    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(15));return g;
    }
    <T extends View> T add(T v,int height){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height);
        p.setMargins(0,dp(5),0,dp(5));panel.addView(v,p);return v;
    }
    void page(){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(INK);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(19),dp(16),dp(19),dp(28));scroll.addView(panel);setContentView(scroll);
        label("❯❯   RF / 24       •       CAMERA ROYALE",13,LIME);
    }
    TextView label(String str,int size,int color){
        TextView t=add(new TextView(this),-2);t.setText(str);t.setTextSize(size);t.setTextColor(color);
        if(size>=20)t.setTypeface(Typeface.DEFAULT_BOLD,Typeface.BOLD_ITALIC);
        return t;
    }
    EditText field(String hint,String value){
        EditText e=add(new EditText(this),dp(54));e.setHint(hint);e.setSingleLine();e.setText(value);
        e.setBackground(bg(PANEL));e.setPadding(dp(15),0,dp(15),0);e.setTextColor(Color.WHITE);e.setHintTextColor(0xffaba8ba);return e;
    }
    Button button(String title,boolean bright,Runnable action){
        Button b=add(new Button(this),dp(52));b.setText(title);b.setBackground(bg(bright?LIME:PANEL));
        b.setTextColor(bright?INK:Color.WHITE);b.setOnClickListener(v->action.run());return b;
    }
    void msg(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            public void handleOnBackPressed(){if(state!=null||solo)leave();else finish();}
        });
        home();
    }
    void home(){
        generation++;busy=false;solo=false;state=null;previous="";active=false;scanning=false;
        if(provider!=null)provider.unbindAll();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        page();TextView hero=label("REAL FIGHT\n24",47,Color.WHITE);
        hero.setPadding(dp(18),dp(18),dp(18),dp(18));
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff7043e3,0xff2a1a48});
        g.setCornerRadius(dp(20));hero.setBackground(g);
        label("OFFLINE   /   30 SECONDS",13,PURPLE);
        button("Camera drill   ↗",true,()->{solo=true;score=0;lastBadge=0;finish=0;arena();});
        label("MULTIPLAYER   /   2–24",13,PURPLE);
        name=field("Call sign",getPreferences(0).getString("name",""));
        host=field("https://your-game-server",getPreferences(0).getString("host",""));
        button("Create room",true,()->join("create"));
        code=field("Six-digit room code","");code.setInputType(2);
        button("Join room",false,()->join("join"));
        label("Play with consenting friends in a clear private space. Stand still to scan. No contact. Camera frames stay on this phone.",14,PURPLE);
    }
    void join(String action){
        String base=host.getText().toString().trim().replaceAll("/+$","");
        try{
            URI u=URI.create(base);
            if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new Exception();
        }catch(Exception e){msg("Enter the HTTPS address of the game server");return;}
        if(busy)return;
        endpoint=base+"/game";
        getPreferences(0).edit().putString("host",base).putString("name",name.getText().toString().trim()).apply();
        send(action,null);
    }
    void leave(){
        if(state!=null){
            JSONObject body=payload("leave",null);String url=endpoint;
            worker.execute(()->{try{post(url,body);}catch(Exception ignored){}});
        }
        home();
    }
    JSONObject payload(String action,Object value){
        try{
            JSONObject data=new JSONObject().put("action",action);
            if(state==null)data.put("name",name.getText().toString().trim()).put("code",code.getText().toString());
            else data.put("key",state.getString("key")).put("code",state.getString("code"));
            if(value!=null)data.put(action.equals("tag")?"badge":"answer",value);
            return data;
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static JSONObject post(String url,JSONObject data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(4000);c.setReadTimeout(4000);
            c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
            try(OutputStream out=c.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}
            if(c.getResponseCode()!=200)throw new IOException();
            try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))){
                String line=in.readLine();if(line==null||line.length()>32000)throw new IOException();
                JSONObject r=new JSONObject(line);
                if(!r.has("error")&&(!r.has("key")||r.optJSONArray("players")==null))throw new IOException();
                return r;
            }
        }finally{c.disconnect();}
    }
    void send(String action,Object value){
        if(busy&&!action.equals("poll")){msg("Connecting…");return;}
        if(!action.equals("poll"))busy=true;
        int token=generation;String url=endpoint;JSONObject body=payload(action,value);
        worker.execute(()->{
            JSONObject response;
            try{response=post(url,body);}catch(Exception e){response=null;}
            JSONObject r=response;
            handler.post(()->{
                if(token!=generation)return;
                if(!action.equals("poll"))busy=false;
                else polling=false;
                if(r==null){if(state!=null)event.setText("Connection lost • retrying");else msg("Check your server address and connection");return;}
                if(r.has("error")){
                    String err=r.optString("error");msg(err);
                    if(err.endsWith("expired"))home();
                    if(action.equals("solve"))answer=new JSONArray();
                    return;
                }
                boolean first=state==null;state=r;if(first)arena();else render();
                if(action.equals("tag"))tag.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            });
        });
    }
    boolean polling;
    final Runnable ticker=new Runnable(){
        public void run(){
            if(!foreground)return;
            if(solo&&finish>0){
                long left=Math.max(0,finish-SystemClock.elapsedRealtime());
                head.setText(score+" HITS     /     "+((left+999)/1000)+"s");
                if(left==0){finish=0;active=false;provider.unbindAll();frame.setVisibility(View.GONE);
                    tag.setText("Try again");event.setText("Drill complete. Best score: "+Math.max(score,getPreferences(0).getInt("best",0)));
                    getPreferences(0).edit().putInt("best",Math.max(score,getPreferences(0).getInt("best",0))).apply();}
            }
            if(state!=null&&!polling&&!busy&&!state.optString("phase").equals("done")){polling=true;send("poll",null);}
            handler.postDelayed(this,750);
        }
    };
    void arena(){
        page();polling=false;getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        head=label("",26,Color.WHITE);event=label("",15,LIME);stats=label("",15,PURPLE);
        frame=add(new FrameLayout(this),Math.min(dp(330),getResources().getDisplayMetrics().widthPixels-dp(40)));
        preview=new PreviewView(this);preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        frame.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        guide=new TextView(this);guide.setText("+");guide.setGravity(Gravity.CENTER);guide.setTextColor(LIME);guide.setTextSize(24);
        GradientDrawable outline=bg(0x00000000);outline.setStroke(dp(2),LIME,dp(9),dp(5));guide.setBackground(outline);
        int side=(int)(frame.getLayoutParams().height*.64);frame.addView(guide,new FrameLayout.LayoutParams(side,side,Gravity.CENTER));
        tag=button("Tag badge",true,this::scan);
        if(!solo){
            repair=button("Repair  +25 HP",false,()->send("task",null));
            rule=label("",16,PURPLE);keys=add(new LinearLayout(this),dp(52));
            for(int i=0;i<4;i++){
                int k=i;Button key=new Button(this);key.setText(icons[i]);key.setTextSize(20);
                keys.addView(key,new LinearLayout.LayoutParams(0,-1,1));
                key.setOnClickListener(v->{if(!busy&&answer.length()<5){answer.put(k);render();if(answer.length()==5)send("solve",answer);}});
            }
            show=button("Show my badge",false,this::badgeDialog);
            start=button("Start match",true,()->send("start",null));players=label("",16,Color.WHITE);
            render();
        }else{
            head.setText("CAMERA DRILL");event.setText("Alternate the two practice badges. The first hit starts the timer.");
            stats.setText("Open targets.html on a second screen.");active=true;camera();
        }
        button(solo?"Exit drill":"Leave match",false,this::leave);
    }
    void badgeDialog(){
        Bitmap bitmap=Bitmap.createBitmap(600,600,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);canvas.drawColor(Color.WHITE);Paint paint=new Paint();
        for(int y=0;y<8;y++)for(int x=0;x<8;x++)if(Badge.ink(x,y,state.optInt("badge")))
            canvas.drawRect(60+x*60,60+y*60,120+x*60,120+y*60,paint);
        ImageView img=new ImageView(this);img.setImageBitmap(bitmap);img.setAdjustViewBounds(true);
        new android.app.AlertDialog.Builder(this).setTitle("Screenshot and print upright").setView(img).setPositiveButton("Close",null).show();
    }
    void render(){
        boolean wait="waiting".equals(state.optString("phase")),live="live".equals(state.optString("phase"));
        int hp=0,hits=0;JSONArray group=state.optJSONArray("players");StringBuilder list=new StringBuilder();
        for(int i=0;i<group.length();i++){
            JSONObject p=group.optJSONObject(i);if(p==null)continue;
            if(p.optString("name").equals(state.optString("me"))){hp=p.optInt("hp");hits=p.optInt("hits");}
            list.append(p.optString("name")).append("    •    ").append(p.optInt("hp")).append(" HP    /    ").append(p.optInt("hits")).append(" hits\n");
        }
        players.setText(list);head.setText(wait?"ROOM  "+state.optString("code"):live?(hp>0?hp+" HP    /    "+hits+" HITS":"SPECTATING"):state.optString("result"));
        int seconds=(state.optInt("left")+999)/1000;
        stats.setText(wait?"Share the code and prepare badges before starting.":live?String.format(java.util.Locale.US,"%d:%02d",seconds/60,seconds%60)+(seconds<=60?"   DOUBLE DAMAGE":""):"Final results");
        event.setText(state.optString("event"));show.setVisibility(wait?0:8);
        start.setVisibility(wait&&state.optBoolean("host")?0:8);start.setEnabled(group.length()>1);
        boolean next=live&&hp>0;
        if(next!=active){active=next;if(active)camera();else if(provider!=null)provider.unbindAll();}
        frame.setVisibility(active?0:8);tag.setVisibility(active?0:8);
        int cool=state.optInt("cool");tag.setEnabled(cool==0);tag.setText(cool>0?"Recharging…":"Tag badge");
        JSONArray task=state.optJSONArray("task");
        repair.setVisibility(active&&task==null?0:8);repair.setEnabled(hp<100&&state.optInt("next")==0);
        repair.setText(state.optInt("next")>0?"Repair in "+((state.optInt("next")+999)/1000)+"s":"Repair  +25 HP");
        rule.setVisibility(active&&task!=null?0:8);keys.setVisibility(rule.getVisibility());
        if(!String.valueOf(task).equals(previous)){previous=String.valueOf(task);answer=new JSONArray();}
        if(task!=null){
            String prompt=state.optBoolean("reverse")?"Reverse":"Repeat";
            for(int k=0;k<task.length();k++)prompt+="  "+icons[task.optInt(k)];
            rule.setText(prompt+"    "+answer.length()+"/5");
        }
    }
    void camera(){
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CAMERA},42);return;
        }
        int token=generation;
        var future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            if(token!=generation||!active)return;
            try{
                provider=future.get();provider.unbindAll();
                Preview stream=new Preview.Builder().build();
                stream.setSurfaceProvider(preview.getSurfaceProvider());
                provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,stream);
            }catch(Exception e){msg("Rear camera unavailable");}
        },androidx.core.content.ContextCompat.getMainExecutor(this));
    }
    @Override public void onRequestPermissionsResult(int request,String[] perms,int[] results){
        super.onRequestPermissionsResult(request,perms,results);
        if(request==42&&active){
            if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)camera();
            else msg("Enable camera in Settings to scan badges");
        }
    }
    void scan(){
        if(solo&&!active){score=lastBadge=0;arena();return;}
        if(!active||scanning||busy)return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){camera();return;}
        Bitmap shot=preview.getBitmap();
        if(shot==null){msg("Waiting for camera");return;}
        int token=generation;scanning=true;
        worker.execute(()->{
            int w=shot.getWidth(),h=shot.getHeight();int[] pixels=new int[w*h];
            shot.getPixels(pixels,0,w,0,0,w,h);shot.recycle();
            int id=Badge.read(pixels,w,h);
            handler.post(()->{
                if(token!=generation)return;
                scanning=false;if(!active||!foreground)return;
                if(id<0){msg("Centre an upright badge in the frame");return;}
                if(!solo){send("tag",id);return;}
                if(id!=4821&&id!=7392){msg("Use the practice targets");return;}
                if(id==lastBadge){msg("Switch to the other badge");return;}
                if(finish==0)finish=SystemClock.elapsedRealtime()+30000;
                if(SystemClock.elapsedRealtime()>=finish)return;
                lastBadge=id;score++;event.setText(id==4821?"Next target   B":"Next target   A");
                tag.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            });
        });
    }
    @Override protected void onResume(){super.onResume();foreground=true;ticker.run();}
    @Override protected void onPause(){foreground=false;handler.removeCallbacks(ticker);super.onPause();}
    @Override protected void onDestroy(){generation++;worker.shutdown();super.onDestroy();}
}
