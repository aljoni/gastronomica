package org.gastronomica.lab.layers;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Launch only a trusted CLI selected at Lab startup. The recording never supplies executable paths. */
record Solver(Path launcher) {
    // The packaged application uses its own JVM and class path. No shell or external JDK.
    static Solver from(String argument) {
        return new Solver("--bundled".equals(argument) ? null : Path.of(argument));
    }
    static boolean windows() {return System.getProperty("os.name").startsWith("Windows");}
    static final Map<String,String> LABELS;
    static {
        var m=new LinkedHashMap<String,String>();
        m.put("watts","Simmer   ·   W"); m.put("stir","Stirring   ·   0–1");
        m.put("flourG","Sauce flour   ·   g"); m.put("doses","Milk portions   ·   1–5");
        m.put("eggG","Egg   ·   g"); m.put("gapMm","Roller gap   ·   mm");
        m.put("knead","Kneading   ·   0–1"); m.put("halfLife","Stress half-life   ·   s");
        m.put("prepStep","Preparation step   ·   s"); m.put("wait","Sauce cooling   ·   s");
        m.put("oven","Oven   ·   °C"); m.put("bake","Baking   ·   s");
        m.put("rest","Rest   ·   s"); m.put("dt","Oven step   ·   s");
        m.put("grid","Grid factor   ·   1–4"); m.put("collapse","Collapse   ·   0–1");
        m.put("contact","Interface   ·   m² K/W"); m.put("mobility","Diffusivity at 60 °C   ·   m²/s");
        LABELS=Collections.unmodifiableMap(m);
    }

    boolean ready() {
        return launcher==null ? Solver.class.getResource("/org/gastronomica/cli/Main.class")!=null
                              : Files.isRegularFile(launcher);
    }

    private static void stop(Process child) {
        if (!child.isAlive()) return;
        child.destroy();
        try {
            if (!child.waitFor(2,java.util.concurrent.TimeUnit.SECONDS)) child.destroyForcibly();
        } catch (InterruptedException e) {
            child.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    private String invoke(List<String> args) throws IOException, InterruptedException {
        if (!ready()) throw new IOException("Build the research CLI with :cli:installDist or specify --cli.");
        List<String> command=new ArrayList<>();
        if (launcher==null || windows()) {
            // Avoid cmd.exe re-interpreting paths with spaces, & or %. Use the installation's own jars.
            command.add(Path.of(System.getProperty("java.home"),"bin",windows()?"java.exe":"java").toString());
            command.add("-Djava.awt.headless=true");
            command.add("-Xmx1g");
            command.add("-cp");
            command.add(launcher==null ? System.getProperty("java.class.path")
                : launcher.toAbsolutePath().getParent().getParent().resolve("lib").toString()+java.io.File.separator+"*");
            command.add("org.gastronomica.cli.Main");
        } else {
            command.add("sh");
            command.add(launcher.toAbsolutePath().toString());
        }
        command.add("--layers");
        command.addAll(args);
        var builder=new ProcessBuilder(command).redirectErrorStream(true);
        for (String key:List.of("_JAVA_OPTIONS","JAVA_TOOL_OPTIONS","JDK_JAVA_OPTIONS")) builder.environment().remove(key);
        var child=builder.start();
        var stop=new Thread(()->stop(child),"Stop layers CLI");
        StringBuilder log=new StringBuilder();
        try {
            Runtime.getRuntime().addShutdownHook(stop);
            try (var input=child.inputReader()) {
                for (String line;(line=input.readLine())!=null;) {
                    if(log.length()<8192) log.append(line).append('\n');
                }
            }
            if (child.waitFor()!=0) throw new IOException("CLI failed. Incomplete results retained.\n"+log);
        } finally {
            stop(child);
            try {Runtime.getRuntime().removeShutdownHook(stop);}
            catch (IllegalStateException ignored) { /* The JVM is already stopping. */ }
        }
        return log.toString();
    }

    Map<String,Double> defaults() throws IOException, InterruptedException {
        var values=new TreeMap<String,Double>();
        for (String line:invoke(List.of("list")).split("\n")) {
            String[] fields=line.split("=",2);
            if (fields.length==2 && LABELS.containsKey(fields[0])) values.put(fields[0],Double.valueOf(fields[1]));
        }
        if (!values.keySet().equals(LABELS.keySet())) throw new IOException("Incompatible --layers list");
        return values;
    }

    Study simulate(Path output, Map<String,Double> settings, Path replay) throws IOException, InterruptedException {
        if (!Files.notExists(output,LinkOption.NOFOLLOW_LINKS))
            throw new FileAlreadyExistsException(output.toString());
        var args=new ArrayList<String>();
        if (replay==null) {
            args.add("run"); args.add(output.toAbsolutePath().toString());
            for (var e:settings.entrySet()) {
                if (!LABELS.containsKey(e.getKey()) || !Double.isFinite(e.getValue()))
                    throw new IllegalArgumentException("Invalid parameter "+e.getKey());
                args.add(e.getKey()+"="+e.getValue());
            }
        } else {
            args.add("replay"); args.add(replay.toAbsolutePath().toString()); args.add(output.toAbsolutePath().toString());
        }
        invoke(args);
        Study data=Study.read(output);
        if (!data.checked()) throw new IOException("CLI did not write SHA256SUMS");
        return data;
    }
}
