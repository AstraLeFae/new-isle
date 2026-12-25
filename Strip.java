import java.awt.image.*;import java.io.*;import javax.imageio.*;
class Strip{public static void main(String[] a)throws Exception{System.setProperty("java.awt.headless","true");int n=a.length-1,h=Integer.parseInt(System.getProperty("h","430"));BufferedImage o=new BufferedImage(1080,h*n,1);
for(int i=0;i<n;i++){BufferedImage b=ImageIO.read(new File(a[i+1]));for(int y=0;y<h-6;y++)for(int x=0;x<1080;x++)o.setRGB(x,i*h+y,b.getRGB(x,y));for(int x=0;x<1080;x++)for(int y=h-6;y<h;y++)o.setRGB(x,i*h+y,0xff0066);}ImageIO.write(o,"png",new File(a[0]));}}
