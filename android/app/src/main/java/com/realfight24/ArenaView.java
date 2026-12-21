package com.realfight24;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import static com.realfight24.MainActivity.*;

final class ArenaView extends View {
    final MainActivity owner;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF bounds=new RectF();
    Arena game;
    boolean running,saved;
    int best;
    long last,flashUntil;
    float w,h,u,r,fx,fy;
    int flash;
    ArenaView(MainActivity owner,boolean drill){
        super(owner);this.owner=owner;game=new Arena(drill);
        best=owner.getPreferences(0).getInt(key(),0);
        setContentDescription("Tap moving targets. Shield before the red ring fills.");
        resume();
    }
    String key(){return game.drill?"drillPoints":"survivalPoints";}
    void resume(){running=true;last=SystemClock.elapsedRealtime();invalidate();}
    void pause(){running=false;}
    void fill(int color){p.setStyle(Paint.Style.FILL);p.setColor(color);}
    void text(String s,float x,float y,float size,int color){
        fill(color);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size*u);drawCanvas.drawText(s,x,y,p);
    }
    Canvas drawCanvas;
    void pill(float x,float y,float width,float height,int color){
        fill(color);drawCanvas.drawRoundRect(x-width/2,y-height/2,x+width/2,y+height/2,14*u,14*u,p);
    }
    @Override protected void onDraw(Canvas c){
        w=getWidth();h=getHeight();if(w==0||h==0)return;
        drawCanvas=c;u=Math.min(w/360f,h/610f);r=30*u;
        long now=SystemClock.elapsedRealtime();
        if(running)game.step(Math.max(0,now-last));
        last=now;
        c.drawColor(0x90070917);
        fill(0x26b5aaff);p.setStrokeWidth(1);
        for(float x=0;x<w;x+=36*u)c.drawLine(x,0,x,h,p);
        for(float y=0;y<h;y+=36*u)c.drawLine(0,y,w,y,p);
        pill(w*.5f,h*.077f,w*.93f,76*u,0xe5141324);
        text(game.drill?"RUSH":"WAVE "+game.wave(),w*.18f,h*.077f-5*u,14,PURPLE);
        text(game.seconds()+"s",w*.5f,h*.077f-5*u,22,Color.WHITE);
        text(""+game.points,w*.81f,h*.077f-5*u,19,LIME);
        fill(0xff494261);c.drawRoundRect(.1f*w,.077f*h+11*u,.9f*w,.077f*h+17*u,3*u,3*u,p);
        fill(game.hp<35?0xffff587f:LIME);
        c.drawRoundRect(.1f*w,.077f*h+11*u,(.1f+.008f*game.hp)*w,.077f*h+17*u,3*u,3*u,p);
        if(game.done()){
            if(!saved){
                saved=true;best=Math.max(best,game.points);
                owner.getPreferences(0).edit().putInt(key(),best).apply();
            }
            c.drawColor(0xee0c0b16);
            text(game.drill?"TIME UP":game.hp==0?"SIGNAL LOST":"SURVIVED",w/2,h*.29f,33,PURPLE);
            text(game.points+" PTS",w/2,h*.41f,45,LIME);
            text("BEST  "+best,w/2,h*.47f,16,Color.WHITE);
            text(game.kills+" DOWN    /    "+game.hits+" HITS    /    "+(100*game.hits/Math.max(1,game.shots))+"% ACCURACY",w/2,h*.57f,13,Color.WHITE);
            pill(w/2,h*.70f,.8f*w,59*u,LIME);text("PLAY AGAIN",w/2,h*.70f+6*u,17,INK);
        }else{
            for(int i=0;i<3;i++)if(game.visible(i))drone(c,i);
            if(game.time<flashUntil){
                p.setColor(flash);p.setStrokeWidth(3*u);
                c.drawLine(w*.5f,h*.82f,fx,fy,p);
                p.setStyle(Paint.Style.STROKE);c.drawCircle(fx,fy,18*u,p);
            }
            text(game.time<game.feedbackUntil?game.feedback:"STREAK   ×"+game.streak,w/2,.175f*h,17,Color.WHITE);
            if(!game.drill){
                long wait=Math.max(0,game.guardReady-game.time);
                boolean guarded=game.time<game.guardUntil;
                pill(w/2,h*.86f,.78f*w,55*u,guarded?LIME:wait>0?PANEL:PURPLE);
                text(guarded?"PROTECTED":wait>0?"SHIELD   "+(wait+999)/1000+"s":"SHIELD",w/2,h*.86f+6*u,17,wait>0&&!guarded?Color.WHITE:INK);
                text("Destroy or block before the red ring fills",w/2,.79f*h,13,Color.WHITE);
            }
            if(running)postInvalidateOnAnimation();
        }
        text("EXIT MATCH",w/2,h*.96f,14,Color.WHITE);
        drawCanvas=null;
    }
    void drone(Canvas c,int i){
        float x=game.x(i)*w,y=game.y(i)*h;
        boolean danger=!game.drill&&i==game.attacker&&game.nextAttack-game.time<=1400;
        int color=danger?0xffff4b71:LIME;
        fill(0xee111122);c.drawCircle(x,y,r,p);
        fill(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2*u);
        c.drawCircle(x,y,r,p);c.drawCircle(x,y,r*.7f,p);
        if(danger){
            float a=r+7*u;bounds.set(x-a,y-a,x+a,y+a);p.setStrokeWidth(6*u);
            c.drawArc(bounds,-90,360*(1-(game.nextAttack-game.time)/1400f),false,p);
        }
        fill(color);c.drawCircle(x,y,r*.48f,p);
        text(""+game.armor[i],x,y+5*u,15,INK);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!running||e.getActionMasked()!=MotionEvent.ACTION_DOWN||w==0)return true;
        float x=e.getX(),y=e.getY();
        if(y>=.915f*h){owner.leave();return true;}
        if(game.done()){
            if(Math.abs(y-.70f*h)<32*u&&Math.abs(x-w/2)<.4f*w){
                game=new Arena(game.drill);saved=false;flashUntil=0;resume();
            }
        }else if(!game.drill&&y>.81f*h){
            if(Math.abs(x-w/2)<.39f*w)game.shield();
        }else if(game.time>=game.ready){
            boolean hit=game.shoot(x,y,w,h,r);
            flashUntil=game.time+100;fx=x;fy=y;flash=hit?LIME:Color.RED;
            if(hit)owner.hitFeedback(this);
        }
        return true;
    }
}
