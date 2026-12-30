package app.steel;
public class TrainTest { public static void main(String[] a){ for(int w=0;w<2;w++)for(int l=1;l<=10;l++){int t=0,n=0;for(Train.Step s:Train.steps(w,l)){t+=s.secs;n++;if(l==1||l==10)System.out.println(w+"/"+l+" "+s.title+" | "+s.detail+" | "+s.secs+" "+s.bpm);}System.out.println(w+"/"+l+" steps "+n+" timed "+t);}}}
