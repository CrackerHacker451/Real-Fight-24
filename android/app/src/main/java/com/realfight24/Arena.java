package com.realfight24;

/** Normalized arena coordinates. Time is foreground play time in milliseconds. */
final class Arena {
    final boolean drill;
    final int[] armor={1,1,1};
    final long[] respawn={0,0,0};
    long time,ready,nextAttack=3500,guardUntil,guardReady;
    int hp=100,hits,shots,streak,points,kills,attacker,blocked;
    String feedback="Tap moving cores";
    long feedbackUntil=1700;
    Arena(boolean drill){this.drill=drill;}
    int wave(){return 1+kills/6;}
    int seconds(){return (int)Math.max(0,((drill?30000:60000)-time+999)/1000);}
    boolean done(){return hp<=0||seconds()==0;}
    boolean visible(int i){return time>=respawn[i]&&(!drill||i==0);}
    float x(int i){
        double phase=time*.002+i*3.2+Math.max(0,time-10000)*.00035;
        return .5f+.36f*(float)Math.sin(phase);
    }
    float y(int i){return (drill?.5f:.28f+.21f*i)+
        (drill?.23f:.035f)*(float)Math.sin(time*.003+i*2);}
    static boolean inside(float dx,float dy,float radius){return dx*dx+dy*dy<=radius*radius;}
    void note(String text){feedback=text;feedbackUntil=time+650;}
    void step(long elapsed){
        if(done())return;
        time+=elapsed;
        if(done()||drill||time<nextAttack)return;
        if(visible(attacker)){
            if(time<guardUntil){blocked++;note("BLOCKED");}
            else {hp=Math.max(0,hp-15);streak=0;note("−15 HP");}
        }
        attacker=(attacker+1)%3;
        nextAttack=time+Math.max(1450,3050-wave()*200);
    }
    void shield(){
        if(done()||drill||time<guardReady)return;
        guardUntil=time+1150;guardReady=time+4800;note("SHIELD UP");
    }
    boolean shoot(float px,float py,float w,float h,float radius){
        if(done()||time<ready)return false;
        ready=time+180;shots++;
        for(int i=0;i<3;i++){
            if(!visible(i)||!inside(px-x(i)*w,py-y(i)*h,radius))continue;
            hits++;streak++;
            int add=100+Math.min(10,streak-1)*20;
            points+=add;note("+"+add);
            if(--armor[i]==0){
                kills++;respawn[i]=time+(drill?300:900);
                armor[i]=drill?1:Math.min(3,1+wave()/2);
                if(!drill&&i==attacker){attacker=(i+1)%3;nextAttack=time+Math.max(1450,2900-wave()*180);}
            }
            return true;
        }
        streak=0;note("MISS");return false;
    }
}
