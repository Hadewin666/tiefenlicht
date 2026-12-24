import android.app.Activity; import android.content.*; import android.content.pm.*; import android.graphics.*; import android.os.*; import android.view.*;
import java.util.*; import java.util.concurrent.TimeUnit; import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.util.ReflectionHelpers; import org.robolectric.util.ReflectionHelpers.ClassParameter;
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk={35,37}, qualifiers="de-rDE-w384dp-h832dp-port-420dpi")
public class StartTest {
  @Test public void start() throws Throwable {
    final List<Throwable> bad = Collections.synchronizedList(new ArrayList<>());
    Thread.setDefaultUncaughtExceptionHandler((t,e)->{ bad.add(e); });
    Context c = RuntimeEnvironment.getApplication();
    LauncherApps la=(LauncherApps)c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
    for (int i=0;i<12;i++){ ActivityInfo ai=new ActivityInfo(); ai.packageName="demo.p"+i; ai.name="demo.p"+i+".Main"; ai.nonLocalizedLabel="App "+i; ai.applicationInfo=new ApplicationInfo(); ai.applicationInfo.packageName=ai.packageName; ai.applicationInfo.uid=10000+i;
      try { LauncherActivityInfo info=Shadow(c,ai); Shadows.shadowOf(la).addActivity(android.os.Process.myUserHandle(), info);} catch(Throwable t){ if(i==0) System.out.println("no LAI: "+t); } }
    Class<? extends Activity> k=(Class<? extends Activity>)Class.forName("io.github.hadewin666.tiefenlicht.HomeActivity");
    Activity a=Robolectric.buildActivity(k).setup().get(); View v=a.getWindow().getDecorView(); Bitmap b=Bitmap.createBitmap(1008,2184,Bitmap.Config.ARGB_8888);
    for(int i=0;i<80;i++){ Thread.sleep(5); Shadows.shadowOf(Looper.getMainLooper()).idleFor(20,TimeUnit.MILLISECONDS); v.draw(new Canvas(b)); }
    int n=0; for(int x=0;x<1008;x+=9) for(int y=0;y<2184;y+=9) if(Color.green(b.getPixel(x,y))>150) n++;
    System.out.println("SDK "+Build.VERSION.SDK_INT+" bright "+n+" uncaught "+bad);
    for(Throwable t:bad) throw t;
    java.lang.reflect.Field f=k.getDeclaredField("apps"); f.setAccessible(true); Object ap=f.get(a); java.lang.reflect.Field g=ap.getClass().getDeclaredField("all"); g.setAccessible(true);
    System.out.println("apps loaded "+((List)g.get(ap)).size()); Assert.assertEquals(12,((List)g.get(ap)).size());
  }
  static Object fill(Class<?> t, Context c, ActivityInfo ai) throws Exception {
    if(t==Context.class) return c; if(t==UserHandle.class) return android.os.Process.myUserHandle(); if(t==ActivityInfo.class) return ai;
    if(t==boolean.class) return false; if(t==int.class) return 0; if(t==long.class) return 0L; if(t==float.class) return 1f;
    if(t.getSimpleName().equals("LauncherActivityInfoInternal")||t.getSimpleName().equals("IncrementalStatesInfo")) return make(t,c,ai); return null; }
  static Object make(Class<?> t, Context c, ActivityInfo ai) throws Exception {
    java.lang.reflect.Constructor<?> best=null; for(java.lang.reflect.Constructor<?> q:t.getDeclaredConstructors()){ if(q.getParameterCount()==0||q.getParameterTypes()[0]==Parcel.class) continue; if(best==null||q.getParameterCount()>best.getParameterCount()) best=q; }
    best.setAccessible(true); Object[] a=new Object[best.getParameterCount()]; for(int i=0;i<a.length;i++) a[i]=fill(best.getParameterTypes()[i],c,ai); return best.newInstance(a); }
  static LauncherActivityInfo Shadow(Context c, ActivityInfo ai) throws Exception { return (LauncherActivityInfo)make(LauncherActivityInfo.class,c,ai); }
}
