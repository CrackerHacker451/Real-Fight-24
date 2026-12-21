package com.realfight24;

final class Badge {
    static boolean ink(int x,int y,int id) {
        if(x<0||y<0||x>7||y>7)return false;
        if(x==0||y==0||x==7||y==7)return true;
        return x>=2&&x<=5&&y>=2&&y<=5&&((id+32768)>>((y-2)*4+x-2)&1)==1;
    }

    // Search the centre of a square preview for the black frame and white inset.
    static int read(int[] pixels,int width,int height) {
        int side=Math.min(width,height);
        for(double d=side*.082;d>=side*.014;d*=.977){
            for(int a=-4;a<=4;a++) for(int b=-4;b<=4;b++){
                double left=width*.5+(a*.20-3.5)*d, top=height*.5+(b*.20-3.5)*d;
                int dark=0,light=255;
                outer: for(int y=0;y<8;y++)for(int x=0;x<8;x++){
                    if(x>=2&&x<=5&&y>=2&&y<=5)continue;
                    int v=pixels[(int)(top+y*d)*width+(int)(left+x*d)]>>8&255;
                    if(x==0||x==7||y==0||y==7)dark=Math.max(dark,v);
                    else light=Math.min(light,v);
                    if(light-dark<55)break outer;
                }
                if(light-dark<55)continue;
                int n=0;
                for(int k=0;k<16;k++){
                    int x=(int)(left+(2+k%4)*d),y=(int)(top+(2+k/4)*d);
                    if((pixels[y*width+x]>>8&255)<(dark+light)/2)n|=1<<k;
                }
                if(n>=33768&&n<=42767)return n-32768;
            }
        }
        return -1;
    }
}
