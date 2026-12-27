package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BatterPocketTest {
    private static BatterPocket chamber(double water,boolean rigid,double spring) {
        return new BatterPocket(20,1e-6,water,rigid,spring);
    }
    private static void budget(BatterPocket.Reading r) {
        assertEquals(0,r.massResidualKg(),1e-18);
        assertEquals(0,r.energyResidualJ(),1e-10);
        assertTrue(r.liquidKg()>=0 && r.vaporKg()>=0);
        assertEquals(r.pressurePa()*r.gasM3(),(287.05*r.airKg()+461.5*r.vaporKg())*(r.tempC()+273.15),1e-12);
    }
    @Test void analyticalDryAirVolumeAndHeatCapacityLimits() {
        for(boolean fixed:new boolean[]{false,true}) {
            var x=chamber(0,fixed,0);
            double cap=x.read().airKg()*(fixed?1006-287.05:1006);
            x.step(1,80,.001);
            var r=x.read();
            assertEquals((20*cap+80*.001)/(cap+.001),r.tempC(),1e-11);
            assertEquals((273.15+r.tempC())/293.15,fixed?r.pressurePa()/101325:r.gasM3()*1e6,1e-12);
            assertEquals(fixed?0:101325*(r.gasM3()-1e-6),r.atmosphereJ(),1e-14);
            budget(r);
        }
    }
    @Test void wetComplianceNearEightyAgreesWithPureWaterSaturationBenchmark() {
        var x=chamber(.0001,false,0);
        for(int i=0;i<10;i++) x.step(10,80,10);
        var r=x.read();
        assertEquals(80,r.tempC(),1e-10);
        assertEquals(353.15/293.15*(101325-2339)/(101325-47414),r.gasM3()*1e6,.002);
        budget(r);
    }
    @Test void finiteWaterExhaustsAndRecondensesWithoutDiffusiveImport() {
        var x=chamber(.0000001,false,0);
        x.step(10,80,1);
        var hot=x.read();
        assertEquals(0,hot.liquidKg());
        budget(hot);
        x.step(10,20,1);
        assertTrue(x.read().liquidKg()>0);
        budget(x.read());
        assertEquals(0,x.read().outVaporKg());
    }
    @Test void dischargeBeforeCoolingCreatesAnUnderpressureAtFixedVolume() {
        var x=chamber(.0001,true,0);
        x.step(20,80,.2);
        var hot=x.read();
        assertTrue(hot.pressurePa()>101325);
        x.discharge();
        assertEquals(101325,x.read().pressurePa(),1e-8);
        assertTrue(x.read().outAirKg()>0 && x.read().outVaporKg()>0);
        assertEquals(hot.tempC(),x.read().tempC());
        budget(x.read());
        x.step(20,20,.2);
        budget(x.read());
        assertTrue(x.read().pressurePa()<101325);
        var before=x.read();
        assertThrows(IllegalStateException.class,x::discharge);
        assertEquals(before,x.read());
    }
    @Test void elasticWorkAndResistanceAreIncludedInTheEnergyRoot() {
        var x=chamber(.0001,false,30000);
        x.step(20,80,.2);
        var s=x.read();
        double strain=s.gasM3()/1e-6-1;
        assertEquals(101325+30000*strain,s.pressurePa(),1e-8);
        assertEquals(.5*30000*1e-6*strain*strain,s.elasticJ(),1e-12);
        budget(s);
        assertThrows(IllegalArgumentException.class,()->x.step(10,100,.1));
        assertThrows(IllegalStateException.class,x::discharge);
        assertEquals(s,x.read());
    }
    @Test void isothermalOutflowCannotSpendMoreThanTheLiquidInventory() {
        var x=chamber(3e-7,true,0);
        x.step(10,80,1);
        var before=x.read();
        assertTrue(before.liquidKg()>0);
        assertThrows(IllegalStateException.class,x::discharge);
        assertEquals(before,x.read());
    }
}
