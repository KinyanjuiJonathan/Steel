package app.steel;
import java.util.*;
public class T {
  static int n; static void eq(Object a,Object b,String m){n++; if(!a.equals(b)) throw new RuntimeException(m+": want "+a+" got "+b);}
  static long at(int d,int h,int m){Calendar c=Calendar.getInstance();c.clear();c.set(2026,11,d,h,m);return c.getTimeInMillis();}
  static Engine.Act run(Engine e,long[] t,long ms){Engine.Act a=Engine.Act.NONE;for(long i=0;i<ms;i+=1000){t[0]+=1000;a=e.tick(1000,t[0]);if(a!=Engine.Act.NONE)return a;}return a;}
  public static void main(String[] x){
    TimeZone.setDefault(TimeZone.getTimeZone("Africa/Nairobi"));
    final List<String> log=new ArrayList<>(); Engine e=new Engine();
    e.log=new Engine.DayLog(){public void closed(String d,long u,long l,boolean g){log.add(d+" "+u/60000+" "+g);}};
    long[] t={at(30,10,0)}; long M=60000;
    eq(Engine.Act.GATE,e.enter("tt",2,t[0]),"gate"); e.startSession(5*M,t[0]);
    eq(Engine.Act.NONE,run(e,t,4*M),"in session");
    e.leave(t[0]); t[0]+=M; eq(Engine.Act.NONE,e.enter("tt",2,t[0]),"grace");
    eq(Engine.Act.SESSION_OVER,run(e,t,2*M),"over"); eq(5*M,e.used,"used");
    e.leave(t[0]); eq(Engine.Act.GATE,e.enter("tt",2,t[0]),"regate"); e.startSession(5*M,t[0]);
    e.leave(t[0]); t[0]+=3*M; eq(Engine.Act.GATE,e.enter("tt",2,t[0]),"expired session"); e.startSession(5*M,t[0]);
    eq(Engine.Act.GATE,e.enter("ig",2,t[0]),"other app gates"); e.leave(t[0]);
    long u=e.used; eq(Engine.Act.NONE,e.enter("wa",1,t[0]),"wa opens"); eq(Engine.Act.NONE,run(e,t,9*M),"wa 9"); eq(Engine.Act.REMIND,run(e,t,2*M),"wa 10");
    eq(Engine.Act.NONE,run(e,t,60*M),"only one reminder"); eq(u,e.used,"wa is free");
    e.leave(t[0]); t[0]+=2*M; e.workUntil=t[0]+60*M; e.enter("wa",1,t[0]); eq(Engine.Act.NONE,run(e,t,19*M),"work 19"); eq(Engine.Act.REMIND,run(e,t,2*M),"work 20"); eq(Engine.Act.REMIND,run(e,t,21*M),"work 40");
    eq(Engine.Act.LOCKED_WORK,e.enter("tt",2,t[0]),"work lock"); e.leave(t[0]); t[0]=e.workUntil; eq(Engine.Act.GATE,e.enter("tt",2,t[0]),"work over");
    e.setLimit(120*M); eq(90*M,e.limit,"raise waits"); e.setLimit(20*M); eq(20*M,e.limit,"lower now"); eq(0L,e.pendingLimit,"pending cleared"); e.setLimit(60*M);
    e.startSession(20*M,t[0]); eq(15*M,e.sessionLeft,"capped"); eq(Engine.Act.WENT_COLD,run(e,t,16*M),"cold"); eq(0L,e.remaining(),"none left");
    e.leave(t[0]); eq(Engine.Act.LOCKED_COLD,e.enter("ig",2,t[0]),"locked"); eq(Engine.Act.NONE,e.enter("wa",1,t[0]),"wa when cold"); e.leave(t[0]);
    t[0]=at(31,4,59); eq(Engine.Act.LOCKED_COLD,e.enter("tt",2,t[0]),"locked before 5"); e.leave(t[0]);
    t[0]=at(31,5,0); eq(Engine.Act.GATE,e.enter("tt",2,t[0]),"fresh day"); eq(60*M,e.limit,"raise applied"); eq("[2026-12-30 20 false]",log.toString(),"bad day");
    t[0]+=24*60*M; e.roll(t[0]); eq("2026-12-31 0 true",log.get(1),"good day over new year"); eq("2027-01-01",e.day,"year");
    t[0]+=72*60*M; e.roll(t[0]); eq(2,log.size(),"untracked days not counted");
    e.resetHour=8; t[0]=at(35,6,0); String d=e.day; e.roll(t[0]); eq(d,e.day,"no going back");
    Engine w=new Engine(); long s=at(30,8,0); w.startWork(8*60*M,s);
    eq(false,w.mayEndWork(s),"not at the start"); eq(false,w.endWork(s+90*M),"not in between"); eq(true,w.working(s+90*M),"still on"); eq(s+180*M,w.nextWindow(s),"first window");
    eq(false,w.mayEndWork(s+180*M-1),"just before"); eq(true,w.mayEndWork(s+180*M),"opens"); eq(true,w.mayEndWork(s+185*M-1),"still open"); eq(false,w.mayEndWork(s+185*M),"shuts");
    w.keepWorking(s+181*M); eq(false,w.endWork(s+182*M),"kept working"); eq(s+360*M,w.nextWindow(s+182*M),"second window"); w.startWork(60*M,s+200*M); eq(s+480*M,w.workUntil,"cannot restart shorter");
    eq(true,w.mayEndWork(s+361*M),"second opens"); eq(0L,w.nextWindow(s+361*M),"no third"); eq(true,w.endWork(s+361*M),"ends"); eq(false,w.working(s+361*M),"off");
    w.startWork(120*M,s+400*M); eq(0L,w.nextWindow(s+401*M),"short one has none"); eq(false,w.endWork(s+519*M),"locked"); eq(false,w.working(s+520*M),"ends by itself");
    w.breakEvery=60*M; w.startWork(120*M,s+600*M); eq(true,w.endWork(s+661*M),"hourly choice");
    System.out.println(n+" checks passed");
  }
}
