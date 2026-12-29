package org.gastronomica.research;

import java.awt.*;
import java.nio.file.*;
import javax.swing.*;

final class ShotEditor {
    private ShotEditor(){}
    static Reel edit(Component parent,Reel current){
        JTextArea text=new JTextArea(current.encode(current.plan()),15, 45);
        text.setFont(new Font(Font.MONOSPACED,Font.PLAIN,14));
        text.getAccessibleContext().setAccessibleName("Editable experimental shot");
        var panel=new JPanel(new BorderLayout(8,8));
        panel.add(new JLabel("<html><b>Experiment &amp; shot</b> &nbsp; / &nbsp; 18 s · 24 ticks per second<br>"+
            "Header &nbsp; A · B · start °C · bath °C · contact · mesh · heat<br>"+
            "Each track starts at tick 0. Add keys up to 431. Last key holds.<br>"+
            "time &nbsp; tick · record seconds (0–600 in tens)<br>"+
            "camera &nbsp; tick · yaw degrees (±360) · elevation (12–80)<br>"+
            "cut &nbsp; tick · depth % (0 full, 100 base)<br>"+
            "field &nbsp; tick · temperature, solid or liquid</html>"),BorderLayout.NORTH);
        panel.add(new JScrollPane(text));
        panel.add(new JLabel("Apply recalculates changed inputs. Save copy writes the text as a new file."),BorderLayout.SOUTH);
        for(;;){
            int option=JOptionPane.showOptionDialog(parent,panel,"Comparative shot  /  .gshot",
                    JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,
                    new Object[]{"Apply","Open…","Save copy…","Original","Cancel"},"Apply");
            if(option<0||option==4)return null;
            try{
                if(option==3){text.setText(Reel.ORIGINAL);continue;}
                if(option==0)return Reel.parse(text.getText());
                var chooser=new JFileChooser();
                if(option==1){
                    if(chooser.showOpenDialog(parent)!=JFileChooser.APPROVE_OPTION)continue;
                    var file=chooser.getSelectedFile().toPath();
                    Reel r=read(file);
                    text.setText(r.encode(r.plan()));
                }else{
                    var r=Reel.parse(text.getText());
                    chooser.setSelectedFile(new java.io.File("Comparison.gshot"));
                    if(chooser.showSaveDialog(parent)!=JFileChooser.APPROVE_OPTION)continue;
                    var name=chooser.getSelectedFile().toString();
                    Path file=Path.of(name.endsWith(".gshot")?name:name+".gshot");
                    save(file,r);
                }
            }catch(Exception ex){
                JOptionPane.showMessageDialog(parent,"Check shot values and use a new local filename.\n"+ex.getMessage());
            }
        }
    }
    static Reel read(Path file)throws java.io.IOException{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new java.io.IOException("Expected a regular file");
        try(var in=Files.newInputStream(file)){
            byte[] b=in.readNBytes(32769);
            if(b.length>32768)throw new java.io.IOException("Project too large");
            return Reel.parse(new String(b,java.nio.charset.StandardCharsets.UTF_8));
        }
    }
    static void save(Path dest,Reel reel)throws java.io.IOException{
        var tmp=Files.createTempFile(dest.toAbsolutePath().getParent(),"shot-",".part");
        try{
            Files.writeString(tmp,reel.encode(reel.plan()));
            if(!reel.equals(read(tmp)))throw new java.io.IOException("Readback mismatch");
            Files.createLink(dest,tmp);
        }finally{Files.deleteIfExists(tmp);}
    }
}
