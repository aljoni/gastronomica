package org.gastronomica.cli;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.regex.Pattern;

import org.gastronomica.Oven;
import org.gastronomica.ThermalProbe;
import org.gastronomica.WheatDough;
import org.junit.jupiter.api.Test;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class OvenScenarioTest {
    private record Result(int status, String text, String error) {}

    private static Result run(String input, String... flags) {
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        int status = Main.run(flags, new ByteArrayInputStream(input.getBytes(UTF_8)),
                new PrintStream(output,true,UTF_8),new PrintStream(errors,true,UTF_8));
        return new Result(status,output.toString(UTF_8),errors.toString(UTF_8));
    }

    private static String execute(String input) {
        var result = run(input,"--oven","-");
        assertEquals(0,result.status(),result.error());
        return result.text();
    }

    private static double number(String line, String field) {
        var match = Pattern.compile("\"" + field + "\":([^,}]+)").matcher(line);
        assertTrue(match.find(),field);
        return Double.parseDouble(match.group(1));
    }

    @Test void exampleMatchesDirectOneSecondApiAndKeepsBothClocks() throws IOException {
        String input;
        try (var file = getClass().getResourceAsStream("/loaf.oven")) {
            assertNotNull(file);
            input = new String(file.readAllBytes(),UTF_8);
        }
        var lines = execute(input).lines().toList();
        assertEquals(5,lines.size());
        assertTrue(lines.getFirst().contains("\"location\":\"empty\",\"specimen\":null"));
        assertTrue(lines.get(1).contains("\"profile\":{\"seconds\":0.0,"));
        assertEquals(120,number(lines.get(1),"seconds"));
        var finalLine = lines.getLast();
        assertTrue(finalLine.contains("\"location\":\"rack\""));
        assertTrue(finalLine.contains("\"profile\":{\"seconds\":1200.0,"));
        assertEquals(1320,number(finalLine,"seconds"));
        var oven = Oven.at(210).advance(120);
        var slab = WheatDough.slab(WheatDough.proofed(.3,.65,26,3600),.045,40);
        for (int i=0;i<900;i++) oven = oven.advance(1,slab);
        for (int i=0;i<300;i++) Oven.cool(22,1,slab);
        var end = slab.observe();
        assertEquals(end.geometry().lengthM(),number(finalLine,"lengthM"));
        var air = Oven.cooling(22);
        assertEquals(ThermalProbe.atM(end,end.geometry().lengthM()/2,air,air),number(finalLine,"centerC"));
        assertEquals(0,number(finalLine,"residualJ"),1e-5);
        assertEquals(0,number(finalLine,"residualKg"),1e-10);
    }

    @Test void changeClimateOnRackAndReturnWithoutReset() {
        var script = """
                oven 190
                dough .300 .65 26 0 .045 10
                advance 10
                out
                climate 145 165 160 18 25 900
                advance 4
                inspect rack "A"
                in
                advance 3
                """;
        String json = execute(script);
        assertEquals(json,execute(script.replace("advance 10","advance 3\nadvance 7")));
        assertTrue(json.contains("\"label\":\"rack \\\"A\\\"\""));
        assertTrue(json.contains("\"wallC\":165.0,\"trayC\":160.0"));
        assertTrue(json.lines().toList().getLast().contains("\"location\":\"oven\""));
        assertEquals(17,number(json.lines().toList().getLast(),"seconds"));
    }

    @Test void rejectInvalidTransitionsAndIgnoredSettings() {
        for (String bad : new String[] {"in", "out", "wait -1", "advance 0.5", "oven 200",
                "climate 110 110 110 2 4 -5", "dough .3 1.8 26 100 .04 40", "inspect"}) {
            var result = run("oven 210\n" + bad, "--oven","-");
            assertEquals(2,result.status(),bad);
            assertTrue(result.error().contains("line 2:"),bad);
        }
        for (String option : new String[] {"--strip", "--oven", "--step", "--ingredients"}) {
            assertNotEquals(0,run("oven 210","--oven",option,"-").status());
        }
    }
}
