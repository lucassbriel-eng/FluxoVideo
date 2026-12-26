package br.app.lumeguard.beta11;
import java.util.*;
import java.nio.charset.StandardCharsets;

// UDP over IPv4 and IPv6. Only the virtual DNS address is routed to the tunnel.
final class Dns {
 static int read(byte[] b,int i){return (b[i]&255)*256+(b[i+1]&255);}
 static void put(byte[] b,int i,int n){b[i]=(byte)(n>>>8);b[i+1]=(byte)n;}
 static int sum(byte[] b,int start,int end,int total){
  for(int i=start;i<end;i+=2)total+=((b[i]&255)<<8)+(i+1<end?b[i+1]&255:0);
  while(total>65535)total=(total&65535)+(total>>>16);
  return 65535-total;
 }
 final String host;
 final byte[] query,header;
 final int end;
 private Dns(byte[] packet,int length,String host,int end,int offset){
  this.host=host;this.end=end-offset;
  header=Arrays.copyOf(packet,offset);
  query=Arrays.copyOfRange(packet,offset,length);
 }
 static Dns from(byte[] b,int n){
  if(n<45||n>b.length)return null;
  int udp;
  if(b[0]==69){
   if(b[9]!=17||read(b,2)!=n||(read(b,6)&16383)!=0||read(b,16)!=0xc000||read(b,18)!=0x0202)return null;
   udp=20;
  }else if((b[0]&240)==96&&n>=65&&b[6]==17&&read(b,4)==n-40){
   if(read(b,24)!=0xfd21||read(b,38)!=2)return null;
   for(int i=26;i<38;i++)if(b[i]!=0)return null;
   udp=40;
  }else return null;
  int offset=udp+8,base=offset+12;
  if(read(b,udp+2)!=53||read(b,udp+4)!=n-udp||(b[offset+2]&248)!=0||read(b,offset+4)!=1)return null;
  int i=base;
  StringBuilder s=new StringBuilder();
  while(i<n&&b[i]!=0){
   int len=b[i++]&255;
   if(len>63||i+len>=n||i+len-base>=255)return null;
   if(s.length()>0)s.append('.');
   for(int j=i;j<i+len;j++)if(b[j]<=32||b[j]==46||b[j]>=127)return null;
   s.append(new String(b,i,len,StandardCharsets.US_ASCII));i+=len;
  }
  if(i+5>n)return null;
  return new Dns(b,n,s.toString().toLowerCase(Locale.ROOT),i+5,offset);
 }
 byte[] error(int code){
  byte[] a=Arrays.copyOf(query,end);
  put(a,2,0x8080|(read(query,2)&0x0110)|code);
  Arrays.fill(a,6,12,(byte)0);
  return a;
 }
 byte[] reply(byte[] a){
  if(a==null||a.length<12)a=error(2);
  int off=header.length,udp=off-8;
  if(a.length>4096-off)a=error(2);
  byte[] r=Arrays.copyOf(header,off+a.length);
  System.arraycopy(a,0,r,off,a.length);
  put(r,off,read(query,0));
  int src=udp==20?12:8,size=udp==20?4:16;
  System.arraycopy(header,src+size,r,src,size);System.arraycopy(header,src,r,src+size,size);
  put(r,udp,53);put(r,udp+2,read(header,udp));put(r,udp+4,r.length-udp);put(r,udp+6,0);
  if(udp==20){put(r,2,r.length);r[8]=64;put(r,10,0);put(r,10,sum(r,0,20,0));}
  else{put(r,4,r.length-40);r[7]=64;}
  int checksum=sum(r,src,r.length,17+r.length-udp);
  put(r,udp+6,checksum==0?65535:checksum);
  return r;
 }
}
