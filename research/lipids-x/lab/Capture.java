package org.gastronomica.research;

import java.io.*;
import java.awt.image.DataBufferByte;
import javax.imageio.ImageIO;
import java.nio.file.*;
import static org.gastronomica.research.ArrayScene.*;

public final class Capture {
    public static void main(String[] args)throws IOException {
        if(args.length!=1&&args.length!=3)throw new IllegalArgumentException("outputDir|movie [shotFile fps]");
        var reel=args.length==1?Reel.DEFAULT:ShotEditor.read(Path.of(args[1]));
        int fps=args.length==1?24:Integer.parseInt(args[2]);
        if(fps<1||fps>Integer.MAX_VALUE/18)throw new IllegalArgumentException("Cadence");
        var p=Comparison.solve(reel.plan());
        if(args[0].equals("movie")){
            for(int i=0;i<18*fps;i++){
                var im=capture(p,reel.at(i,fps,p.plan().scale()*4));
                System.out.write(((DataBufferByte)im.getRaster().getDataBuffer()).getData());
                if(System.out.checkError())throw new IOException("Video pipe closed");
            }
            return;
        }
        var dir=Files.createDirectory(Path.of(args[0]));
        for(int i:new int[]{0,120,300,370,431}){
            var im=capture(p,reel.at(i,24,p.plan().scale()*4));
            ImageIO.write(im,"png",dir.resolve("Frame"+i+".png").toFile());
        }
    }
}
