package de.jarvis.lernmodus;
import android.view.*;
import android.graphics.*;

class Orb extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Main a;
    android.widget.TextView hint;
    static final String[] LABEL={"Bereit","Ich höre zu","Ich denke nach","Ich spreche","Ich lerne","Du kannst weiterreden"};
    static final int[] HUE={215,179,276,32,137,333};
    static final int[] LIGHT={0xff77caff,0xff69fffb,0xffdfa0ff,0xffffbf69,0xff7bff99,0xffff89c5};
    int previous=-1;
    long preview=-1;
    int state(){
        if(a.tts.playing)return 3;
        if(Wake.processing||a.tts.preparing)return 2;
        if(Wake.listening||a.busy)return 1;
        if(Learning.running.get()||Teaching.active.get())return 4;
        if(a.thinking)return 2;
        if(Wake.following(a))return 5;
        return 0;
    }
    void updateHint(int mode,boolean demo){
        int key=mode+(demo?10:0);
        if(previous==key)return;
        previous=key;
        post(()->{
            if(!isAttachedToWindow()||previous!=key)return;
            String title=demo?"Farbtest · "+LABEL[mode]:new String[]{
                "Tippen zum Sprechen · Halten für Farbtest","Ich höre zu · Tippen zum Stoppen",
                "Ich denke nach","Zum Unterbrechen „Jarvis“ sagen","Jarvis lernt · Tippen zum Unterbrechen",
                "Weiterreden ohne „Jarvis“ · Tippen beendet"}[mode];
            setContentDescription(title);
            if(hint!=null){hint.setText(title);hint.setTextColor(LIGHT[mode]);}
        });
    }
    static int tint(int hue,float value){return Color.HSVToColor(new float[]{hue,.88f,value});}
    Orb(Main ctx){
        super(ctx);a=ctx;setContentDescription("Sprechen oder stoppen");
        setOnLongClickListener(v->{
            if(state()==0)preview=android.os.SystemClock.elapsedRealtime();
            return true;
        });
        setOnClickListener(v->{
            if(preview>=0){preview=-1;return;}
            if(Wake.listening||Wake.processing||Wake.following(a)){Wake.cancelTurn();a.dashboard.updateSound();return;}
            a.listen(false);
        });
    }
    void circle(Canvas c,float r,int color,float width){
        p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);c.drawCircle(0,0,r,p);
    }
    protected void onDraw(Canvas c){
        float r=Math.min(getHeight(),getWidth())*.355f;if(r<1)return;
        c.translate(getWidth()*.5f,getHeight()*.5f);
        int mode=state();
        long now=android.os.SystemClock.elapsedRealtime();
        if(mode!=0||now-preview>=LABEL.length*1500)preview=-1;
        boolean demo=preview>=0;
        if(demo)mode=(int)((now-preview)/1500);
        updateHint(mode,demo);
        boolean active=mode!=0;
        double t=now*.001;
        float phase=(float)(t*(active?2.2:.67));
        int cyan=LIGHT[mode],h=HUE[mode];
        p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
        p.setShader(new RadialGradient(0,0,r*1.4f,new int[]{tint(h,.65f),tint(h,.47f),tint(h,1f)&0x75ffffff,0},new float[]{0,.48f,.65f,1},Shader.TileMode.CLAMP));
        c.drawCircle(0,0,1.4f*r,p);
        p.setShader(new RadialGradient(-r*.34f,-r*.55f,1.6f*r,new int[]{tint(h,.95f),tint(h,.58f),tint(h,.25f),tint(h,.7f)},null,Shader.TileMode.CLAMP));
        c.drawCircle(0,0,r*.81f,p);
        circle(c,r*.82f,cyan,1.5f);circle(c,r*1.03f,cyan&0x60ffffff,1);
        for(int i=0;i<120;i++){
            double theta=i*Math.PI/60;
            float x=(float)Math.cos(theta),y=(float)Math.sin(theta);
            p.setColor(cyan&(i%10==0?0xbbffffff:0x55ffffff));
            c.drawLine(x*r*.99f,y*r*.99f,x*r*(i%10==0?.94f:.97f),y*r*(i%10==0?.94f:.97f),p);
        }
        p.setStrokeWidth(r*.013f);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(cyan);
        float b=r*1.03f;
        for(int i=0;i<3;i++)c.drawArc(-b,-b,b,b,(float)(t*20)%360+i*120,27,false,p);
        for(int j=0;j<39;j++){
            float v=j/38f;
            p.setColor(Color.HSVToColor(115,new float[]{h-15+v*34,.46f,1f}));
            p.setStrokeWidth(1.35f);
            Path path=new Path();
            for(int i=0;i<=100;i++){
                float x=(i-50)/50f;
                double shape=Math.sqrt(Math.max(0,1-x*x));
                float y=(float)(shape*((v-.5)*1.13+.14*Math.sin(x*5+phase+v*4)+.09*Math.cos(8*x-2*phase+v*3)));
                if(i==0)path.moveTo(x*r*.81f,y*r*.81f);else path.lineTo(x*r*.81f,y*r*.81f);
            }
            c.drawPath(path,p);
        }
        p.setStyle(Paint.Style.FILL);p.setColor(tint(h,.14f)&0xceffffff);c.drawCircle(0,0,r*.33f,p);
        p.setStyle(Paint.Style.STROKE);p.setColor(0xffe6fbff);p.setStrokeWidth(r*.037f);
        for(int j=-3;j<=3;j++){
            float y=r*(.045f+.14f*(float)Math.abs(Math.cos(j*.85+phase*(active?3:.35)))*(1-.18f*Math.abs(j)));
            c.drawLine(j*r*.063f,-y,j*r*.063f,y,p);
        }
        if(isShown())postInvalidateDelayed(active?45:90);
    }
}
