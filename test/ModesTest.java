package app.steel;
import java.util.*;
public class ModesTest {
  static int n; static void eq(Object a,Object b,String m){n++; if(!a.equals(b)) throw new RuntimeException(m+": want "+a+" got "+b);}
  static byte[] pkt(String host,int opt){ // IPv4 UDP DNS question from 10.111.222.1:40000
    byte[] q=new byte[12+host.length()+2+4+opt]; q[0]=0x12;q[1]=0x34;q[2]=1;q[5]=1;if(opt>0)q[11]=1;int i=12;
    for(String l:host.split("\\.")){q[i++]=(byte)l.length();for(char c:l.toCharArray())q[i++]=(byte)c;} i++;q[i+1]=1;q[i+3]=1;
    byte[] p=new byte[28+q.length];p[0]=0x45;p[2]=(byte)(p.length>>8);p[3]=(byte)p.length;p[8]=64;p[9]=17;byte[] a={10,111,(byte)222,1,10,111,(byte)222,2};System.arraycopy(a,0,p,12,8);
    p[20]=(byte)(40000>>8);p[21]=(byte)40000;p[23]=53;p[24]=(byte)((8+q.length)>>8);p[25]=(byte)(8+q.length);System.arraycopy(q,0,p,28,q.length);return p;}
  static long t(int d,int h,int m){Calendar c=Calendar.getInstance();c.clear();c.set(2026,11,d,h,m);return c.getTimeInMillis();}
  public static void main(String[] x){
    TimeZone.setDefault(TimeZone.getTimeZone("Africa/Nairobi"));
    byte[] p=pkt("GoogleAds.g.doubleclick.net",11); byte[] big=Arrays.copyOf(p,9000); byte[] q=Dns.query(big,p.length);
    eq("googleads.g.doubleclick.net",Dns.host(q),"host"); eq(true,Dns.isAd(Dns.host(q)),"ad");
    for(String s:new String[]{"www.youtube.com","i.ytimg.com","notdoubleclick.net","web.whatsapp.net","google.com"})eq(false,Dns.isAd(s),s);
    byte[] r=Dns.reply(p,Dns.refuse(q)); eq(0,Dns.sum(r,0,20,0),"ip sum"); int ul=Dns.u16(r,24);
    eq(0,Dns.sum(r,20,ul,17+ul+Dns.u16(r,12)+Dns.u16(r,14)+Dns.u16(r,16)+Dns.u16(r,18)),"udp sum");
    eq(40000,Dns.u16(r,22),"back to sender"); eq(53,Dns.u16(r,20),"from 53"); eq(3,r[31]&15,"no such name"); eq(0x1234,Dns.u16(r,28),"id"); eq(0,Dns.u16(r,38),"no extras"); eq(r.length,Dns.u16(r,2),"length"); eq(1,(int)r[19],"to .1");
    Random rnd=new Random(1); for(int i=0;i<200000;i++){byte[] b=p.clone();for(int k=0;k<4;k++)b[rnd.nextInt(b.length)]=(byte)rnd.nextInt();byte[] z=Dns.query(b,1+rnd.nextInt(b.length));if(z!=null){String h=Dns.host(z);if(Dns.isAd(h))Dns.reply(b,Dns.refuse(z));}} n++;
    Insights w=new Insights(); w.skip.add("home"); w.kid.add(new long[]{t(23,18,0),t(23,19,0)});
    for(int d=20;d<27;d++){w.event(18,"",t(d,19,59));w.event(1,"home",t(d,19,59));w.event(1,"tt",t(d,20,30));w.event(2,"tt",t(d,20,40));w.event(1,"tt",t(d,20,40));w.event(16,"",t(d,22,d==22?0:30));w.event(1,"wa",t(d,23,50));w.event(2,"wa",t(d+1,0,20));}
    // kid watches from 17:30 to 19:30 on one day; only the hour outside Kid Mode counts
    Insights k=new Insights(); k.kid.add(new long[]{t(23,18,0),t(23,19,0)}); k.event(1,"yt",t(23,17,30)); k.event(2,"yt",t(23,19,30)); eq(60*60000L,k.total,"kid time left out"); eq(0L,k.hour[18],"kid hour");
    eq(7*120*60000L-30*60000L,w.app.get("tt"),"tt"); eq(7*30*60000L,w.app.get("wa"),"wa"); eq(7*20*60000L,w.hour[0]-0L,"after midnight"); eq(20,w.peak(),"peak"); eq("[tt, wa]",w.top(5).toString(),"top");
    for(String s:w.advice("TikTok",0))System.out.println("- "+s); System.out.println(w.days()+" days, "+w.unlocks+" unlocks, "+Insights.mins(w.perDay(w.total)));
    eq(25,Awards.total(),"awards");
    long wed=t(30,17,20); eq(40*60000L,Sched.due(wed,1,1020,1080,""),"daily"); eq(0L,Sched.due(wed,0,1020,1080,""),"off"); eq(40*60000L,Sched.due(wed,2,1020,1080,""),"weekday"); eq(0L,Sched.due(wed,3,1020,1080,""),"not weekend");
    eq(0L,Sched.due(wed,1,1020,1080,Sched.date(wed)),"once a day"); eq(40*60000L,Sched.due(wed+86400000L,1,1020,1080,Sched.date(wed)),"next day"); eq(0L,Sched.due(t(30,18,0),1,1020,1080,""),"after"); eq(0L,Sched.due(t(30,16,59),1,1020,1080,""),"before"); eq(60*60000L,Sched.due(t(27,17,0),3,1020,1080,""),"sunday"); eq("17:05",Sched.clock(1025),"clock");
    System.out.println(n+" checks passed");
  }}
