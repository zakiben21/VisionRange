package com.visionrange.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.google.ar.core.*;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import java.util.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class MainActivity extends Activity {
    private GLSurfaceView gl;
    private TextView rangeText, statusText, modeText;
    private Button saveButton;
    private Reticle reticle;
    private volatile Session session;
    private volatile boolean depthEnabled, allowPlanes=false;
    private boolean glRunning=false, installRequested=false, permissionRequested=false;
    private volatile int generation=0;
    private volatile Target target=new Target(.5f,.5f);
    private volatile Reading lastReading;
    private final StringBuilder log=new StringBuilder("timestamp_ms,method,distance_m,mad_m,samples,target_x,target_y\n");
    private int savedCount=0;
    private static final int BG=Color.rgb(16,26,34), GREEN=Color.rgb(98,230,181);
    private static class Target { final float x,y; Target(float x,float y){this.x=x;this.y=y;} }
    private static class Reading {
        final long time=SystemClock.elapsedRealtime(); final float metres,mad; final String method; final int count; final Target target;
        Reading(float metres,float mad,String method,int count,Target target){this.metres=metres;this.mad=mad;this.method=method;this.count=count;this.target=target;}
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);return t;}
    private Button button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(13);b.setOnClickListener(v->action.run());return b;}
    private LinearLayout panel(){LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(16),dp(10),dp(16),dp(10));p.setBackgroundColor(0xE6101A22);return p;}
    private void addRow(LinearLayout p, Button... buttons){LinearLayout row=new LinearLayout(this);for(Button b:buttons)row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));p.addView(row);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(BG);
        gl=new GLSurfaceView(this);gl.setEGLContextClientVersion(2);gl.setPreserveEGLContextOnPause(true);gl.setRenderer(new RangeRenderer());gl.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        // Prevent the renderer from running while permissions/install are pending.
        gl.onPause(); root.addView(gl,new FrameLayout.LayoutParams(-1,-1));
        reticle=new Reticle();root.addView(reticle,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=panel();TextView title=label("VisionRange  /  LIVE",20,GREEN);title.setTypeface(null,Typeface.BOLD);top.addView(title);
        modeText=label("Checking ARCore…",13,Color.WHITE);top.addView(modeText);top.addView(label("Tap an object • move gently sideways",13,0xFFCFDAE0));
        root.addView(top,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        LinearLayout bottom=panel();rangeText=label("— m",42,GREEN);rangeText.setGravity(Gravity.CENTER);bottom.addView(rangeText);statusText=label("Waiting for camera",14,Color.WHITE);statusText.setGravity(Gravity.CENTER);bottom.addView(statusText);
        Switch plane=new Switch(this);plane.setText("Allow plane-only fallback");plane.setTextColor(Color.WHITE);plane.setOnCheckedChangeListener((b,checked)->{allowPlanes=checked;resetTarget(target.x,target.y);});bottom.addView(plane);
        saveButton=button("Save reading",this::save);saveButton.setEnabled(false);addRow(bottom,button("Center",()->resetTarget(.5f,.5f)),saveButton);
        addRow(bottom,button("Camera report",this::report),button("Share CSV",()->share("VisionRange measurements",log.toString(),"text/csv")));
        addRow(bottom,button("Retry camera",this::startSession));
        root.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));setContentView(root);
    }
    private void resetTarget(float x,float y){target=new Target(x,y);lastReading=null;rangeText.setText("— m");statusText.setText("Acquiring new target…");saveButton.setEnabled(false);reticle.invalidate();}
    @Override protected void onResume(){super.onResume();startSession();}
    private void startSession(){
        if(glRunning)return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            if(!permissionRequested){permissionRequested=true;requestPermissions(new String[]{Manifest.permission.CAMERA},10);}else{modeText.setText("Camera permission required");statusText.setText("Enable Camera in Android app settings, then retry.");}return;
        }
        try{
            ArCoreApk.InstallStatus install=ArCoreApk.getInstance().requestInstall(this,!installRequested);
            if(install==ArCoreApk.InstallStatus.INSTALL_REQUESTED){installRequested=true;modeText.setText("Install or update Google Play Services for AR");return;}
            if(session==null){
                Session candidate=new Session(this);
                try{Config config=new Config(candidate);depthEnabled=candidate.isDepthModeSupported(Config.DepthMode.AUTOMATIC);config.setDepthMode(depthEnabled?Config.DepthMode.AUTOMATIC:Config.DepthMode.DISABLED);config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);config.setFocusMode(Config.FocusMode.AUTO);candidate.configure(config);session=candidate;}
                catch(Exception e){candidate.close();throw e;}
            }
            session.resume(); generation++; glRunning=true;gl.onResume();
            modeText.setText(depthEnabled?"ARCore Depth • metric range":"ARCore • plane-only hardware");
            statusText.setText(depthEnabled?"Move slowly to build depth":"Depth unavailable. Enable plane fallback for flat surfaces.");
        }catch(Exception e){modeText.setText("AR session unavailable");statusText.setText(e.getClass().getSimpleName()+": "+(e.getMessage()==null?"Check AR services and device support.":e.getMessage()));}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] result){super.onRequestPermissionsResult(request,permissions,result);if(request==10&&result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)startSession();else if(request==10)statusText.setText("Camera permission denied. Enable it in Settings.");}
    @Override protected void onPause(){super.onPause();generation++;if(glRunning){gl.onPause();glRunning=false;if(session!=null)session.pause();}lastReading=null;saveButton.setEnabled(false);rangeText.setText("— m");}
    @Override protected void onDestroy(){if(session!=null){session.close();session=null;}super.onDestroy();}
    private void publish(Reading reading,String message,int epoch,Target measured){runOnUiThread(()->{
        if(epoch!=generation||target!=measured||!glRunning)return;lastReading=reading;saveButton.setEnabled(reading!=null);rangeText.setText(reading==null?"— m":String.format(Locale.US,"%.2f m",reading.metres));statusText.setText(message);
    });}
    private void save(){Reading r=lastReading;if(r==null||r.target!=target||SystemClock.elapsedRealtime()-r.time>700){Toast.makeText(this,"No fresh range to save",Toast.LENGTH_SHORT).show();return;}
        log.append(String.format(Locale.US,"%d,%s,%.5f,%.5f,%d,%.4f,%.4f%n",System.currentTimeMillis(),r.method,r.metres,r.mad,r.count,r.target.x,r.target.y));savedCount++;Toast.makeText(this,"Saved #"+savedCount,Toast.LENGTH_SHORT).show();
    }
    private void share(String subject,String text,String mime){Intent intent=new Intent(Intent.ACTION_SEND);intent.setType(mime);intent.putExtra(Intent.EXTRA_SUBJECT,subject);intent.putExtra(Intent.EXTRA_TEXT,text);startActivity(Intent.createChooser(intent,"Share"));}
    private void report(){String text=CameraReport.describe(this)+"\n\nAR session: "+(session!=null?"created":"not created")+"\nARCore depth enabled: "+depthEnabled;TextView content=label(text,13,Color.WHITE);content.setTextIsSelectable(true);content.setPadding(dp(16),dp(12),dp(16),dp(12));ScrollView scroll=new ScrollView(this);scroll.addView(content);new AlertDialog.Builder(this).setTitle("Camera diagnostics").setView(scroll).setPositiveButton("Close",null).setNeutralButton("Share",(d,w)->share("VisionRange camera report",text,"text/plain")).show();}
    private class Reticle extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Reticle(){super(MainActivity.this);setContentDescription("Tap to select measurement point");}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float x=target.x*getWidth(), y=target.y*getHeight();paint.setColor(GREEN);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));float r=dp(15);canvas.drawCircle(x,y,r,paint);canvas.drawLine(x-r-dp(7),y,x-dp(5),y,paint);canvas.drawLine(x+dp(5),y,x+r+dp(7),y,paint);canvas.drawLine(x,y-r-dp(7),x,y-dp(5),paint);canvas.drawLine(x,y+dp(5),x,y+r+dp(7),paint);}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)return true;if(e.getAction()==MotionEvent.ACTION_UP){resetTarget(Math.max(0,Math.min(.999f,e.getX()/getWidth())),Math.max(0,Math.min(.999f,e.getY()/getHeight())));performClick();return true;}return true;}
        @Override public boolean performClick(){super.performClick();return true;}
    }
    private class RangeRenderer implements GLSurfaceView.Renderer {
        private final CameraBackground background=new CameraBackground();
        private final ArrayDeque<Float> history=new ArrayDeque<>();
        private int width,height,boundGeneration=-1,rotation=-1;
        private Session boundSession; private boolean geometryDirty=true, ready=false;
        private long lastTick=0,lastFrame=-1; private Target previousTarget; private String lastMethod="";
        @Override public void onSurfaceCreated(GL10 ignored,EGLConfig config){GLES20.glClearColor(0,0,0,1);try{background.init();ready=true;}catch(RuntimeException e){ready=false;runOnUiThread(()->statusText.setText("Graphics initialization failed: "+e.getMessage()));}boundSession=null;geometryDirty=true;}
        @Override public void onSurfaceChanged(GL10 ignored,int w,int h){width=w;height=h;GLES20.glViewport(0,0,w,h);geometryDirty=true;}
        @Override public void onDrawFrame(GL10 ignored){
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);Session s=session;int epoch=generation;if(s==null||!ready||width==0||height==0)return;
            Target measured=target;
            try{
                if(boundSession!=s||boundGeneration!=epoch){s.setCameraTextureName(background.texture);boundSession=s;boundGeneration=epoch;geometryDirty=true;history.clear();lastFrame=-1;lastMethod="";}
                int rot=getWindowManager().getDefaultDisplay().getRotation();if(geometryDirty||rotation!=rot){s.setDisplayGeometry(rot,width,height);geometryDirty=false;rotation=rot;}
                Frame frame=s.update();background.draw(frame);long now=SystemClock.elapsedRealtime();if(now-lastTick<125)return;lastTick=now;
                if(previousTarget!=measured){history.clear();previousTarget=measured;lastMethod="";}
                if(frame.getTimestamp()==0||frame.getCamera().getTrackingState()!=TrackingState.TRACKING){history.clear();publish(null,"Tracking not ready • move gently in good light",epoch,measured);return;}
                if(frame.getTimestamp()==lastFrame){history.clear();publish(null,"Waiting for a fresh camera frame",epoch,measured);return;}lastFrame=frame.getTimestamp();
                HitResult depth=null, plane=null;
                for(HitResult hit:frame.hitTest(measured.x*width,measured.y*height)){
                    Trackable t=hit.getTrackable();if(t.getTrackingState()!=TrackingState.TRACKING)continue;
                    float d=hit.getDistance();if(!Float.isFinite(d)||d<=0)continue;
                    if(t instanceof DepthPoint&&depth==null)depth=hit;
                    if(t instanceof Plane&&plane==null&&((Plane)t).isPoseInPolygon(hit.getHitPose()))plane=hit;
                }
                HitResult chosen=depth!=null?depth:allowPlanes?plane:null;
                if(chosen==null){history.clear();lastMethod="";publish(null,"No valid surface • aim at a textured object and move sideways",epoch,measured);return;}
                String method=depth!=null?"DEPTH":"PLANE";float d=chosen.getDistance();
                if(!method.equals(lastMethod)){history.clear();lastMethod=method;}
                if(!history.isEmpty()&&Math.abs(d-history.peekLast())>Math.max(.15f,.15f*history.peekLast()))history.clear();
                history.add(d);while(history.size()>5)history.removeFirst();float[] a=new float[history.size()];int i=0;for(float v:history)a[i++]=v;
                if(a.length<3){publish(null,"Collecting stable samples…",epoch,measured);return;}
                float med=RangeMath.median(a),mad=RangeMath.mad(a);
                if(mad>Math.max(.04f,.05f*med)){publish(null,"Unstable range • hold steady",epoch,measured);return;}
                Reading reading=new Reading(med,mad,method,a.length,measured);
                publish(reading,String.format(Locale.US,"%s • %d samples • spread %.1f cm%s",method,a.length,mad*100,(med<.5f||med>5f)?" • outside preferred range":""),epoch,measured);
            }catch(CameraNotAvailableException e){publish(null,"Camera unavailable • restart app or release other camera apps",epoch,measured);}
             catch(RuntimeException e){history.clear();publish(null,"AR error: "+e.getClass().getSimpleName(),epoch,measured);}
        }
    }
}
