#!/bin/sh
# Run from a JDK 21 shell. First argument is a class path containing LiquidCheck.
set -eu
cpdir=$1
echo 'n,column,reversed,viscosity_m2_s,transfer_rate,requested_substeps,s,steps,markers,x_mm,z_mm,front_mm,heat_J,thermal_error_J,kinetic_J,potential_J,external_J,viscous_grid_J,projection_grid_J,transfer_J,gravity_discrepancy_J,delta_mechanical_J,max_gain_J,divergence_per_s,peak_m_s,marked_grid_ratio,most_markers_per_cell,first_origin_right_g,checkpoint_bytes,elapsed_s'
run(){
    java -Xmx768m -cp "$cpdir" org.gastronomica.research.LiquidCheck series . "$@"
}
for n in 4 6 8; do
    run "$n" true false .0001 .4 0
    run "$n" false true .0001 .4 0
done
run 4 false false .0001 .4 0
for f in 0 Infinity; do
    run 4 true false .0001 "$f" 0
    run 4 false true .0001 "$f" 0
done
for nu in 0 .0005; do
    run 4 true false "$nu" .4 0
    run 4 false true "$nu" .4 0
done
# Time refinement at fixed dx, then dx refinement at fixed cap
for k in 5 10 20; do run 6 true false .0001 .4 "$k"; done
for n in 4 8 12; do run "$n" true false .0001 .4 20; done
for k in 10 20 40; do run 6 false true .0001 .4 "$k"; done
for n in 4 8 12; do run "$n" false true .0001 .4 40; done
run 16 true false .0001 .4 24
for f in 1.6 4; do run 16 true false .0001 "$f" 20; done
