import org.junit.runner.*; import org.junit.runner.manipulation.Filter; import org.junit.runner.notification.Failure;
public class One { public static void main(String[] a) throws Exception {
  Request r=Request.aClass(Class.forName(a[0])).filterWith(new Filter(){ public boolean shouldRun(Description d){ return d.isSuite()||d.getMethodName().matches(a[1]+"(\\[.*)?"); } public String describe(){return a[1];}});
  long t=System.nanoTime(); Result x=new JUnitCore().run(r); System.out.println("RESULT "+a[1]+" run "+x.getRunCount()+" failed "+x.getFailureCount()+" s "+(System.nanoTime()-t)/1000000000);
  for(Failure f:x.getFailures()) { String s=f.getTrace(); System.out.println("RESULT  "+s.substring(0,Math.min(900,s.length()))); } System.exit(0);}}
