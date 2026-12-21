package com.realfight24;

public class ArenaTest {
    static void check(boolean result,String reason){
        if(!result)throw new AssertionError(reason);
    }
    static boolean hit(Arena a,int i){
        return a.shoot(a.x(i)*360,a.y(i)*640,360,640,30);
    }
    public static void main(String[] args){
        Arena a=new Arena(true);
        check(!a.shoot(0,0,360,640,30)&&a.points==0,"empty space is a miss");
        check(!hit(a,0)&&a.shots==1,"cooldown blocks double taps");
        a.step(180);
        check(hit(a,0)&&a.points==100&&!a.visible(0),"first hit despawns target");
        a.step(300);
        check(hit(a,0)&&a.points==220,"streak bonus");
        a.step(300);
        check(!a.shoot(0,0,360,640,30)&&a.streak==0,"miss breaks combo");
        a.step(30000);
        check(a.done()&&!hit(a,0)&&a.points==220,"no scoring after timeout");
        Arena b=new Arena(false);
        b.step(3000);b.shield();b.step(500);
        check(b.blocked==1&&b.hp==100,"shield blocks one shot");
        b.shield();b.step(2850);
        check(b.hp==85,"shield cannot be spammed");
        b.step(3000);
        while(!b.done())b.step(50);
        check(b.hp==0,"defeat on zero health");
        Arena c=new Arena(false);
        c.step(3400);hit(c,0);c.step(100);
        check(c.hp==100&&c.attacker==1,"intercept before impact");
        for(int i=0;i<1200&&!c.done();i++){
            c.step(50);
            if(c.visible(c.attacker))hit(c,c.attacker);
        }
        check(c.wave()>1&&c.hp>0&&c.seconds()==0,"survival victory and wave progression");
        System.out.println("Arena checks passed");
    }
}
