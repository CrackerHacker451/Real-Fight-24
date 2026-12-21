package com.realfight24;
class BadgeTest {
    public static void main(String[] args){
        int[] frame=new int[360*400];
        if(Badge.read(frame,360,400)!=-1)throw new AssertionError();
        for(int n:new int[]{1000,4821,7392,9999})for(int d:new int[]{6,12,20,27}){
            for(int y=0;y<400;y++)for(int x=0;x<360;x++){
                boolean ink=Badge.ink(Math.floorDiv(x-182,d)+4,Math.floorDiv(y-199,d)+4,n);
                frame[y*360+x]=ink?0xff101010:0xffededed;
            }
            if(Badge.read(frame,360,400)!=n)throw new AssertionError(n+" / "+d);
        }
        System.out.println("16 badge frames and one blank frame passed");
    }
}
