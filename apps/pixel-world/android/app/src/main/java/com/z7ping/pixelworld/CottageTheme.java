package com.z7ping.pixelworld;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** 320 x 202 full-width cottage, based on the approved dynamic prototype. */
final class CottageTheme implements WorldTheme {
    private final Paint paint=new Paint();
    private final Path path=new Path();
    private Canvas c;
    @Override public String id(){return "village-cottage";}
    @Override public String name(){return "田园小屋";}
    private void r(float x,float y,float w,float h,int color){
        if(w<=0||h<=0)return;
        paint.setColor(color);paint.setAntiAlias(false);
        c.drawRect(Math.round(x),Math.round(y),Math.round(x+w),Math.round(y+h),paint);
    }
    private void polygon(int color,int... xy){
        path.reset();path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.close();paint.setColor(color);c.drawPath(path,paint);
    }
    private void oval(float x,float y,float w,float h,int color){
        r(x+4,y,w-8,h,color);r(x,y+3,w,h-6,color);r(x+2,y+1,w-4,h-2,color);
    }
    private void tree(int x,int y,float s,boolean fruit,boolean icy,boolean night,int season,int leaf,int shade){
        oval(x-3,y+37*s,27*s,7,shade);
        r(x+9*s,y+19*s,5*s,22*s,0xff80654e);r(x+9*s,y+29*s,2*s,12*s,0xffaa8864);
        int dark=night?0xff2b4a40:icy?0xff829e9f:season==2?0xffad7946:0xff4e7d55;
        r(x+5*s,y+3*s,14*s,31*s,dark);r(x,y+12*s,25*s,16*s,dark);
        r(x+7*s,y,9*s,5*s,leaf);r(x+4*s,y+5*s,18*s,21*s,leaf);
        r(x+1*s,y+11*s,25*s,11*s,leaf);r(x+7*s,y+25*s,13*s,5*s,leaf);
        r(x+6*s,y+6*s,6*s,7*s,icy?0xffe9f2ef:season==2?0xffd6a365:night?0xff64836a:0xff93b97d);
        if(icy)r(x+3*s,y+5*s,19*s,3*s,0xffeef6f4);
        if(fruit&&!icy){int col=season==0?0xffefd4ce:season==1?0xffd8b45b:0xffb76549;
            r(x+5*s,y+16*s,2*s,2*s,col);r(x+13*s,y+8*s,2*s,2*s,col);
            r(x+18*s,y+20*s,2*s,2*s,col);r(x+10*s,y+25*s,2*s,2*s,col);}
    }
    @Override public void draw(Canvas canvas,Frame f){
        c=canvas;
        try { drawWorld(f); } finally { c=null; }
    }
    private void drawWorld(Frame f){
        boolean night=f.light==WorldState.Light.NIGHT,dusk=f.light==WorldState.Light.DUSK;
        boolean morning=f.period==WorldState.Period.MORNING;
        boolean rain=f.weather==WorldState.Weather.RAIN,snow=f.weather==WorldState.Weather.SNOW;
        boolean icy=snow||f.season==3,autumn=f.season==2,cloudy=f.weather!=WorldState.Weather.CLEAR;
        int step=f.step;
        int sky=night?0xff24344e:dusk?0xffd9a2a1:cloudy?0xff95acb9:morning?0xffb1dce3:0xff8fc8dc;
        int horizon=night?0xff41536a:dusk?0xfff2c2a0:cloudy?0xffbfccd0:0xffd8e8de;
        int far=night?0xff394e64:dusk?0xffb39ba4:0xff91b9b9;
        int near=night?0xff375b56:dusk?0xff819080:0xff769e87;
        int ground=icy?(night?0xffb2c3cb:0xffe1edec):night?0xff344e41:autumn?0xffb9ae74:dusk?0xffa2a16d:0xff9cbd7d;
        int grass=icy?0xffa5c0c4:night?0xff50705b:autumn?0xff98935e:0xff75a269;
        int leaf=icy?0xff9db8b2:night?0xff375a4b:autumn?0xffc48b4f:f.season==1?0xff4c8857:0xff6a9b64;
        int shade=icy?0xffbecfd2:night?0xff293f37:autumn?0xff99885a:0xff799d65;
        r(0,0,320,202,sky);
        for(int i=0;i<5;i++)r(0,74+i*6,320,6,i>2?horizon:night?0xff35475f:dusk?0xffe9b5a5:cloudy?0xffaebfc6:0xffc1e1e2);
        if(!cloudy){
            int sun=night?0xfff0e4ba:dusk?0xfff5d091:0xfffff0b6;
            r(276,17,10,22,sun);r(272,21,18,14,sun);r(270,25,22,6,sun);
            if(night){r(282,15,17,17,sky);for(int i=0;i<25;i++)r((i*71+9)%317,(i*23+3)%83,i%4==0?2:1,1,0xffeee8cd);}
        }
        if(!night||cloudy)for(int i=0;i<6;i++){
            int x=(i*61+step/5)%365-30,y=21+i%3*15,col=night?0xff485a70:rain?0xff8197a5:cloudy?0xffc9d4d7:0xffe6f1ed;
            r(x,y,31,5,col);r(x+5,y-5,23,5,col);r(x+11,y-8,12,3,col);
        }
        for(int i=0;i<320;i+=5){int y=92-(int)Math.round(20*Math.sin(i/26.0)+13*Math.sin(i/14.0));r(i,y,5,202-y,far);}
        for(int i=0;i<320;i+=5){int y=119-(int)Math.round(10*Math.sin(i/20.0)+7*Math.sin(i/37.0));r(i,y,5,202-y,near);}
        r(0,141,320,61,ground);
        for(int i=0;i<100;i++){int x=i*73%318,y=146+i*31%55;r(x,y,2,1,grass);if(i%8==0&&!icy){r(x,y-3,1,3,grass);r(x-1,y-4,3,2,autumn?0xffc78050:0xffe8d2ac);}}
        tree(4,100,1.15f,true,icy,night,f.season,leaf,shade);
        tree(58,111,.8f,true,icy,night,f.season,leaf,shade);
        tree(106,95,1.15f,true,icy,night,f.season,leaf,shade);
        tree(149,101,.8f,false,icy,night,f.season,leaf,shade);
        tree(292,84,1.1f,true,icy,night,f.season,leaf,shade);
        for(int i=0;i<6;i++){int x=87+i*9;r(x,142,2,11,night?0xff8c8673:0xffc4ad88);if(i<5){r(x+2,145,7,2,0xffb29a77);r(x+2,149,7,2,0xffb29a77);}}
        polygon(night?0xff82796c:icy?0xffcad0cb:0xffd4c2a1,212,141,225,141,230,151,237,159,244,169,248,179,258,191,272,202,229,202,218,190,215,179,209,168,206,157);
        for(int i=0;i<14;i++)r(216+i*7%29,151+i*11%48,2,1,night?0xff696c63:0xffb8aa91);
        house(f,night,dusk,rain,icy,shade);
        garden(f,night,icy,leaf);
        pond(f,night,icy,leaf,shade);
        coop(f,night,icy);
        resident(f,night,rain,icy,shade);
        if(!night&&!rain&&!snow){
            int x=187+step/3%19,y=176;
            r(x,y,8,3,0xffc59a72);r(x+6,y-3,4,5,0xffc59a72);r(x+6,y-4,1,2,0xff9f795b);
            r(x+9,y-4,1,2,0xff9f795b);r(x-3,y-2,3,2,0xffc59a72);r(x+1,y+3,1,2,0xff967052);r(x+6,y+3,1,2,0xff967052);
        }
        if(f.season==0&&!rain&&!snow&&!night)for(int i=0;i<4;i++){
            int x=112+i*43+(step+i*5)%13,y=136+i%2*13+(int)Math.round(Math.sin(step/3.0+i)*3);
            r(x-1,y,2,1,0xffeed69f);r(x+2,y,2,1,0xffeed69f);r(x+1,y+1,1,1,0xff897455);
        }
        if(autumn&&!rain&&!snow)for(int i=0;i<13;i++)r((i*31+step/3)%320,115+(i*13+step/2)%79,2,1,0xffc99556);
        if(night&&!rain&&!snow&&!icy)for(int i=0;i<14;i++)if((i+step)%5!=0){
            int x=104+(i*47+step/4)%210,y=126+(i*17+step/3)%70;
            if(i%3==0)r(x-1,y-1,3,3,0x44d8cf74);r(x,y,1,1,0xffe3d496);
        }
        if(rain||snow)for(int i=0;i<90;i++)r((i*53+(rain?step:step/2))%320,(i*37+step*(rain?6:2))%202,snow?2:1,rain?4:2,rain?0x99d8e7eb:0xccf7ffff);
    }
    private void house(Frame f,boolean night,boolean dusk,boolean rain,boolean icy,int shade){
        oval(174,139,104,9,shade);
        int wall=night?0xffa69b86:dusk?0xffd6b49b:0xffecd5b5,roof=night?0xff76515d:dusk?0xffa46b61:0xffb36b53,rd=night?0xff553e4a:0xff865044;
        r(180,108,87,36,0xff7c6553);r(182,108,83,34,wall);r(247,84,9,20,0xff996b5e);r(245,81,13,3,0xff865c53);
        for(int i=0;i<5;i++)r(248,87+i*3,7,1,0xff765249);
        for(int i=0;i<12;i++){r(170+i*4,109-i*3,107-i*8,3,roof);if(i%3==0)r(174+i*4,109-i*3,99-i*8,1,rd);if(icy)r(170+i*4,108-i*3,107-i*8,1,0xfff2f7f5);}
        r(170,111,107,4,rd);r(183,115,81,3,night?0xff8c7c70:0xffd3b38e);
        r(182,139,83,4,0xff90765b);r(185,115,3,24,0xffa78869);r(260,115,3,24,0xffa78869);
        r(217,119,14,23,0xff775544);r(219,121,10,20,0xffa88360);r(220,123,1,16,0xff916f54);r(226,132,2,2,0xffebcc8a);r(214,143,20,3,0xffae987c);
        for(int x=191;x<=242;x+=51){
            r(x,119,14,15,0xff795f4c);r(x+2,121,10,11,dusk?0xfff6ce7a:night?0xff526276:0xff8eb7c1);
            r(x+7,121,1,11,0xff795f4c);r(x+2,126,10,1,0xff795f4c);r(x-1,134,16,2,0xffa98c6c);
            if(!icy){r(x+1,134,12,3,0xff785e4d);r(x+2,132,3,2,0xffb87b7b);r(x+7,131,3,3,0xffd4b472);}
        }
        r(219,100,10,7,rd);r(221,101,6,4,dusk?0xfff4d38d:night?0xff526276:0xffb7d1ce);
        if(!night&&(dusk||rain||icy))for(int i=0;i<5;i++){int k=(i*6+f.step)%30;r(250+k/5,77-k,4+k/8,3,0xaaeff1e5);}
        if(icy)r(182,140,34,2,0xfff2f6f4);
    }
    private void garden(Frame f,boolean night,boolean icy,int leaf){
        r(105,153,65,37,0xff94785c);r(108,156,59,31,icy?0xffcfdbd6:night?0xff584f43:0xffa5805f);
        for(int row=0;row<3;row++){
            r(111,159+row*9,53,6,icy?0xffc0cfcc:night?0xff453f35:0xff8e6e50);
            if(!icy)for(int i=0;i<7;i++){int x=112+i*7,y=159+row*9;r(x,y,1,4,leaf);r(x-2,y,5,2,leaf);r(x,y+3,2,2,row==0?0xffd6b66c:row==1?0xffd69563:0xff7faa69);if(row==2)r(x-1,y+1,4,3,0xff9bbf7e);}
        }
        for(int x=104;x<=170;x+=11){r(x,151,2,7,0xffc2ad87);r(x,186,2,7,0xffc2ad87);}
        r(104,153,68,1,0xffbaa27c);r(104,189,68,1,0xffbaa27c);
    }
    private void pond(Frame f,boolean night,boolean icy,int leaf,int shade){
        oval(251,169,63,28,shade);oval(254,169,57,25,icy?0xffb3d0d5:night?0xff547c82:0xff87b6b8);oval(257,172,51,19,icy?0xffd8e8e8:night?0xff456f7b:0xff6ca3b0);
        for(int i=0;i<10;i++)r(260+(i*11+(icy?0:f.step/3))%42,175+i*5%13,5,1,icy?0xffeef6f7:night?0xff81a0aa:0xffadd0d3);
        if(!icy){for(int i=0;i<2;i++){int x=265+i*29;r(x,178+i*5,7,3,leaf);if(f.season==1)r(x+2,176+i*5,3,2,0xffe4b4b8);}
            for(int i=0;i<4;i++){r(303+i*3,168-i%2,1,7,leaf);r(303+i*3,166-i%2,2,3,0xffa79568);}}
    }
    private void coop(Frame f,boolean night,boolean icy){
        r(284,117,24,22,0xffb69978);r(282,116,28,3,0xff825c46);r(285,113,22,3,0xff997153);r(290,110,12,3,0xffb48963);
        if(icy)r(285,112,22,2,0xffeef6f5);
        r(292,124,8,15,0xff715643);r(286,139,2,5,0xff8c7357);r(304,139,2,5,0xff8c7357);
        if(!night&&f.weather!=WorldState.Weather.RAIN&&f.weather!=WorldState.Weather.SNOW)for(int i=0;i<3;i++){
            int x=276+i*9+(f.step/3+i*3)%5,y=147+i%2*7;
            r(x,y,6,4,0xffe6d3b7);r(x+4,y-2,3,4,0xffe6d3b7);r(x+5,y-3,2,1,0xffbd6654);r(x+7,y,2,1,0xffc79a55);r(x+1,y+4,1,2,0xff99794c);r(x+4,y+4,1,2,0xff99794c);
        }
    }
    private void resident(Frame f,boolean night,boolean rain,boolean icy,int shade){
        if(night)return;
        WorldState.Activity action=WorldState.activity(f.period,f.weather,icy);
        int x=action==WorldState.Activity.WATER?174+f.step/6%5:action==WorldState.Activity.FISH?244:208+f.step/4%8;
        int y=action==WorldState.Activity.WATER?163:action==WorldState.Activity.FISH?171:145;
        oval(x-3,y+13,12,3,shade);r(x,y,7,3,0xff6a5245);r(x+1,y+3,5,5,0xffe5ba94);
        r(x,y+8,7,5,icy?0xffb78062:0xffb87652);r(x+1,y+13,2,4,0xff4c6362);r(x+5,y+13,2,4,0xff4c6362);
        if(action==WorldState.Activity.WATER){r(x-6,y+9,5,5,0xff789da1);r(x-9,y+10,3,1,0xff789da1);for(int i=0;i<3;i++)r(x-10-i,y+12+(f.step+i)%4,1,1,0xffb7e2e5);}
        if(action==WorldState.Activity.FISH){r(x+6,y+8,8,1,0xff947653);r(x+13,y+9,1,6,0xffd0c1a8);r(x+12,y+15,2,1,0xffd58e71);}
        if(rain){r(x-6,y-4,18,3,0xffd7a760);r(x-3,y-7,12,3,0xffd7a760);r(x+7,y-1,1,10,0xff80694e);}
    }
}
