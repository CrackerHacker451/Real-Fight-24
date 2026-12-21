package com.realfight24;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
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
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends ComponentActivity {
    static final int INK=0xff0b0b12,LIME=0xffceff59,PURPLE=0xffc0aaff,PANEL=0xff242231;
    final Handler handler=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final String[] icons={"◆","●","▲","✚"};
    LinearLayout panel,keys,targetButtons;
    TextView head,event,stats,players,rule;
    EditText name,host,code;
    Button fireBtn,repair,start,show;
    PreviewView preview;
    FrameLayout frame;
    GunOverlayView overlayView;
    ProcessCameraProvider provider;
    JSONObject state;
    JSONArray answer=new JSONArray();
    String endpoint,previous="";
    int generation,score,lastBadge;
    long finish;
    boolean foreground,busy,solo,active;

    int currentTargetBadge = -1;
    String currentTargetName = "";
    int currentTargetHp = 100;
    ToneGenerator toneGenerator;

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

    class GunOverlayView extends View {
        Paint paint = new Paint();
        float recoil = 0;
        float flashOpacity = 0;

        public GunOverlayView(Context context) {
            super(context);
            paint.setAntiAlias(true);
        }

        public void triggerFire() {
            this.recoil = dp(35);
            this.flashOpacity = 1.0f;
            postInvalidate();

            handler.post(new Runnable() {
                int step = 0;
                public void run() {
                    step++;
                    recoil = Math.max(0, recoil - dp(6));
                    flashOpacity = Math.max(0, flashOpacity - 0.2f);
                    postInvalidate();
                    if (step < 6) handler.postDelayed(this, 30);
                }
            });
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;

            float cx = w / 2f, cy = h / 2f;

            // Sci-Fi Crosshair
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(LIME);
            canvas.drawCircle(cx, cy, dp(30), paint);

            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, dp(4), paint);

            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(cx - dp(45), cy, cx - dp(12), cy, paint);
            canvas.drawLine(cx + dp(12), cy, cx + dp(45), cy, paint);
            canvas.drawLine(cx, cy - dp(45), cx, cy - dp(12), paint);
            canvas.drawLine(cx, cy + dp(12), cx, cy + dp(50), paint);

            // Target Lock Box
            if (!currentTargetName.isEmpty()) {
                paint.setColor(flashOpacity > 0 ? 0xffff3366 : PURPLE);
                paint.setStrokeWidth(dp(3));
                float boxSize = dp(55);
                canvas.drawRoundRect(cx - boxSize, cy - boxSize, cx + boxSize, cy + boxSize, dp(8), dp(8), paint);

                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(dp(13));
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                String labelStr = "🎯 " + currentTargetName.toUpperCase() + " [" + currentTargetHp + " HP]";
                float tw = paint.measureText(labelStr);
                canvas.drawText(labelStr, cx - tw / 2, cy - boxSize - dp(10), paint);
            }

            // FPV Sci-Fi Gun Graphic (Bottom Right)
            float gunX = w - dp(120);
            float gunY = h - dp(140) + recoil;

            // Gun Body
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff1d1c28);
            canvas.drawRoundRect(new RectF(gunX, gunY + dp(30), gunX + dp(110), gunY + dp(150)), dp(12), dp(12), paint);

            // Barrel
            paint.setColor(0xff333145);
            canvas.drawRoundRect(new RectF(gunX - dp(35), gunY + dp(15), gunX + dp(50), gunY + dp(50)), dp(6), dp(6), paint);

            // Neon Energy Core
            paint.setColor(LIME);
            canvas.drawRoundRect(new RectF(gunX + dp(15), gunY + dp(40), gunX + dp(60), gunY + dp(58)), dp(4), dp(4), paint);

            // Muzzle Tip
            float tipX = gunX - dp(35);
            float tipY = gunY + dp(32);

            // Muzzle Flash & Laser Beam
            if (flashOpacity > 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(7));
                paint.setColor(Color.argb((int)(flashOpacity * 255), 255, 60, 100));
                canvas.drawLine(tipX, tipY, cx, cy, paint);

                paint.setStrokeWidth(dp(3));
                paint.setColor(Color.argb((int)(flashOpacity * 255), 255, 255, 220));
                canvas.drawLine(tipX, tipY, cx, cy, paint);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb((int)(flashOpacity * 255), 255, 210, 50));
                canvas.drawCircle(tipX, tipY, dp(22) * flashOpacity, paint);
                paint.setColor(Color.argb((int)(flashOpacity * 255), 255, 255, 255));
                canvas.drawCircle(tipX, tipY, dp(10) * flashOpacity, paint);
            }
        }
    }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        } catch (Exception ignored) {}
        EmbeddedServer.start();
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            public void handleOnBackPressed(){if(state!=null||solo)leave();else finish();}
        });
        home();
    }

    void home(){
        generation++;busy=false;solo=false;state=null;previous="";active=false;
        if(provider!=null)provider.unbindAll();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        page();TextView hero=label("REAL FIGHT\n24",47,Color.WHITE);
        hero.setPadding(dp(18),dp(18),dp(18),dp(18));
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff7043e3,0xff2a1a48});
        g.setCornerRadius(dp(20));hero.setBackground(g);

        label("FPS AR BATTLE   /   NO PAPER BADGES",13,LIME);
        button("⚡ Play vs AI Bots",true,this::startBotMatch);

        label("OFFLINE DRILL   /   30 SECONDS",13,PURPLE);
        button("Camera drill   ↗",false,()->{solo=true;score=0;lastBadge=0;finish=0;arena();});

        label("MULTIPLAYER LOBBY",13,PURPLE);
        name=field("Call sign",getPreferences(0).getString("name","Player"));
        String defaultHost = getPreferences(0).getString("host", EmbeddedServer.getUrl());
        if(defaultHost.isEmpty()) defaultHost = EmbeddedServer.getUrl();
        host=field("Game server URL", defaultHost);
        button("Create room",true,()->join("create"));
        code=field("Six-digit room code","");code.setInputType(2);
        button("Join room",false,()->join("join"));
        label("Self-hosted embedded game server active on localhost. Aim FPV camera gun and shoot opponents directly!",14,PURPLE);
    }

    void startBotMatch(){
        String rawCallSign = name != null ? name.getText().toString().trim() : "Player";
        if(rawCallSign.isEmpty()) rawCallSign = "Player";
        final String playerCallSign = rawCallSign;
        String base = EmbeddedServer.getUrl();
        endpoint = base + "/game";
        getPreferences(0).edit().putString("host", base).putString("name", playerCallSign).apply();

        busy = false;
        int token = generation;
        worker.execute(() -> {
            try {
                JSONObject createReq = new JSONObject().put("action", "create").put("name", playerCallSign);
                JSONObject createResp = post(endpoint, createReq);
                if (createResp == null || createResp.has("error")) throw new Exception("Failed to create room");

                JSONObject botReq = new JSONObject().put("action", "add_bots").put("code", createResp.getString("code")).put("key", createResp.getString("key"));
                post(endpoint, botReq);

                JSONObject startReq = new JSONObject().put("action", "start").put("code", createResp.getString("code")).put("key", createResp.getString("key"));
                JSONObject startResp = post(endpoint, startReq);

                handler.post(() -> {
                    if (token != generation) return;
                    state = startResp != null ? startResp : createResp;
                    arena();
                });
            } catch (Exception e) {
                handler.post(() -> msg("Could not start bot match: " + e.getMessage()));
            }
        });
    }

    void join(String action){
        String base=host.getText().toString().trim().replaceAll("/+$","");
        if(base.isEmpty()) base = EmbeddedServer.getUrl();
        try{
            URI u=URI.create(base);
            if((!"https".equals(u.getScheme()) && !"http".equals(u.getScheme()))||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new Exception();
        }catch(Exception e){msg("Enter valid HTTP or HTTPS address of game server");return;}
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
                if(r==null){if(state!=null)event.setText("Connection lost • retrying");else msg("Check server connection");return;}
                if(r.has("error")){
                    String err=r.optString("error");msg(err);
                    if(err.endsWith("expired"))home();
                    if(action.equals("solve"))answer=new JSONArray();
                    return;
                }
                boolean first=state==null;state=r;if(first)arena();else render();
            });
        });
    }

    boolean polling;
    final Runnable ticker=new Runnable(){
        public void run(){
            if(!foreground)return;
            if(solo&&finish>0){
                long left=Math.max(0,finish-SystemClock.elapsedRealtime());
                head.setText(score+" KILLS     /     "+((left+999)/1000)+"s");
                if(left==0){finish=0;active=false;provider.unbindAll();frame.setVisibility(View.GONE);
                    fireBtn.setText("Try again");event.setText("Drill complete. Best score: "+Math.max(score,getPreferences(0).getInt("best",0)));
                    getPreferences(0).edit().putInt("best",Math.max(score,getPreferences(0).getInt("best",0))).apply();}
            }
            if(state!=null&&!polling&&!busy&&!state.optString("phase").equals("done")){polling=true;send("poll",null);}
            handler.postDelayed(this,750);
        }
    };

    void arena(){
        page();polling=false;getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        head=label("",26,Color.WHITE);event=label("",15,LIME);stats=label("",15,PURPLE);

        int viewHeight = Math.min(dp(360), getResources().getDisplayMetrics().widthPixels - dp(30));
        frame = add(new FrameLayout(this), viewHeight);

        preview = new PreviewView(this);
        preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        frame.addView(preview, new FrameLayout.LayoutParams(-1, -1));

        overlayView = new GunOverlayView(this);
        frame.addView(overlayView, new FrameLayout.LayoutParams(-1, -1));

        // Tap screen to shoot!
        frame.setOnClickListener(v -> fireGun());

        fireBtn = button("🔥  SHOOT LASER GUN", true, this::fireGun);

        targetButtons = add(new LinearLayout(this), -2);
        targetButtons.setOrientation(LinearLayout.VERTICAL);

        if(!solo){
            repair=button("Repair / Reload  +25 HP",false,()->send("task",null));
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
            head.setText("FPS CAMERA DRILL");event.setText("Aim camera and tap SHOOT LASER GUN or tap screen to fire!");
            stats.setText("30 Second Speed Drill");active=true;camera();
            renderSoloTargets();
        }
        button(solo?"Exit drill":"Leave match",false,this::leave);
    }

    void fireGun() {
        if (!active || busy) return;
        if (toneGenerator != null) {
            toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP2, 100);
        }
        if (fireBtn != null) {
            fireBtn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
        if (overlayView != null) {
            overlayView.triggerFire();
        }

        if (solo) {
            if (finish == 0) finish = SystemClock.elapsedRealtime() + 30000;
            if (SystemClock.elapsedRealtime() >= finish) return;
            score++;
            event.setText("💥 DIRECT HIT! Score: " + score);
            return;
        }

        if (currentTargetBadge > 0) {
            send("tag", currentTargetBadge);
        } else {
            msg("No target locked! Select an opponent below.");
        }
    }

    void renderSoloTargets(){
        targetButtons.removeAllViews();
        currentTargetName = "Target Alpha";
        currentTargetHp = 100;
        if (overlayView != null) overlayView.invalidate();
    }

    void badgeDialog(){
        Bitmap bitmap=Bitmap.createBitmap(600,600,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);canvas.drawColor(Color.WHITE);Paint paint=new Paint();
        for(int y=0;y<8;y++)for(int x=0;x<8;x++)if(Badge.ink(x,y,state.optInt("badge")))
            canvas.drawRect(60+x*60,60+y*60,120+x*60,120+y*60,paint);
        ImageView img=new ImageView(this);img.setImageBitmap(bitmap);img.setAdjustViewBounds(true);
        new android.app.AlertDialog.Builder(this).setTitle("Your Badge").setView(img).setPositiveButton("Close",null).show();
    }

    void render(){
        if(solo) return;
        boolean wait="waiting".equals(state.optString("phase")),live="live".equals(state.optString("phase"));
        int hp=0,hits=0;JSONArray group=state.optJSONArray("players");StringBuilder list=new StringBuilder();
        targetButtons.removeAllViews();

        List<JSONObject> opponents = new ArrayList<>();

        for(int i=0;i<group.length();i++){
            JSONObject p=group.optJSONObject(i);if(p==null)continue;
            String pName = p.optString("name");
            int pHp = p.optInt("hp");
            int pHits = p.optInt("hits");

            if(pName.equals(state.optString("me"))){hp=pHp;hits=pHits;}
            else if(pHp > 0) opponents.add(p);

            list.append(pName).append("    •    ").append(pHp).append(" HP    /    ").append(pHits).append(" hits\n");
        }

        if (live && !opponents.isEmpty()) {
            boolean currentValid = false;
            for (JSONObject opp : opponents) {
                if (opp.optInt("badge") == currentTargetBadge) {
                    currentTargetName = opp.optString("name");
                    currentTargetHp = opp.optInt("hp");
                    currentValid = true;
                    break;
                }
            }
            if (!currentValid) {
                JSONObject firstOpp = opponents.get(0);
                currentTargetBadge = firstOpp.optInt("badge");
                currentTargetName = firstOpp.optString("name");
                currentTargetHp = firstOpp.optInt("hp");
            }

            for (JSONObject opp : opponents) {
                int bId = opp.optInt("badge");
                String oName = opp.optString("name");
                int oHp = opp.optInt("hp");
                boolean isLocked = (bId == currentTargetBadge);

                Button targetBtn = new Button(this);
                targetBtn.setText((isLocked ? "🎯 LOCKED: " : "⚡ LOCK TARGET: ") + oName.toUpperCase() + " (" + oHp + " HP)");
                targetBtn.setBackground(bg(isLocked ? LIME : PANEL));
                targetBtn.setTextColor(isLocked ? INK : Color.WHITE);
                targetBtn.setOnClickListener(v -> {
                    currentTargetBadge = bId;
                    currentTargetName = oName;
                    currentTargetHp = oHp;
                    render();
                    fireGun();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
                lp.setMargins(0, dp(4), 0, dp(4));
                targetButtons.addView(targetBtn, lp);
            }
        } else {
            currentTargetBadge = -1;
            currentTargetName = "";
            currentTargetHp = 0;
        }

        if (overlayView != null) overlayView.invalidate();

        players.setText(list);
        head.setText(wait?"ROOM  "+state.optString("code"):live?(hp>0?hp+" HP    /    "+hits+" KILLS":"SPECTATING"):state.optString("result"));
        int seconds=(state.optInt("left")+999)/1000;
        stats.setText(wait?"Share room code or tap Start Match.":live?String.format(java.util.Locale.US,"%d:%02d",seconds/60,seconds%60)+(seconds<=60?"   DOUBLE DAMAGE":""):"Final results");
        event.setText(state.optString("event"));show.setVisibility(wait?0:8);
        start.setVisibility(wait&&state.optBoolean("host")?0:8);start.setEnabled(group.length()>1);
        boolean next=live&&hp>0;
        if(next!=active){active=next;if(active)camera();else if(provider!=null)provider.unbindAll();}
        frame.setVisibility(active?0:8);fireBtn.setVisibility(active?0:8);
        int cool=state.optInt("cool");fireBtn.setEnabled(cool==0);
        fireBtn.setText(cool>0?"RECHARGING LASER "+(cool/1000)+"s":"🔥  SHOOT LASER GUN");

        JSONArray task=state.optJSONArray("task");
        repair.setVisibility(active&&task==null?0:8);repair.setEnabled(hp<100&&state.optInt("next")==0);
        repair.setText(state.optInt("next")>0?"Repair in "+((state.optInt("next")+999)/1000)+"s":"Reload / Repair  +25 HP");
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
            else msg("Enable camera in Settings to view FPV HUD");
        }
    }

    @Override protected void onResume(){super.onResume();foreground=true;ticker.run();}
    @Override protected void onPause(){foreground=false;handler.removeCallbacks(ticker);super.onPause();}
    @Override protected void onDestroy(){
        generation++;worker.shutdown();
        if(toneGenerator!=null){toneGenerator.release();toneGenerator=null;}
        super.onDestroy();
    }
}
