#!/usr/bin/env node
"use strict";
// node Independent.cjs /directory
// Inputs: 2_2_split.csv, 2_2_flat.csv, warm_split.csv, warm_flat.csv from Comparison.
// Success: eight endpoint summaries and PASS 488 ledger rows with maximum absolute errors.
//
// Independent discretisation check of this one fixture, not empirical validation.
// Instead of updating pair fluxes and tracking peak/channel inventories, gather
// six neighbours per cell, store absolute enthalpy and invert the monotone
// intact heating curve. Invalid for cooling, drainage or moving material.
const fs = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
assert.equal(process.argv.length, 3, "Usage: node Independent.cjs /directory");

// Gerlei et al. (2024) Tables 3–4, doi:10.3390/foods13203305, CC BY 4.0.
// S and D in percent, H in J/g. Assay assumptions and attribution in Evidence.md.
const samples = {
  AMF:   { S: [42.40, 13.89,  2.71,  0.23], D: [49.07, 14.87,  1.10,  0.01], H: 61.96 },
  AMF41: { S: [67.99, 44.36, 23.29, 13.40], D: [78.06, 69.37, 44.32, 26.16], H: 76.14 }
};
const knots = [10, 20, 30, 35];
const nx = 24, ny = 16, stride = nx * ny, count = stride * 8;
const pitch = 0.002, kg = 917 * pitch ** 3, k = 0.175, cp = 2000, dt = 0.5, bath = 34;
const links = new Float64Array(stride);
for (let i = 0; i < stride; i++) {
  const x = i % nx, y = Math.floor(i / nx);
  const contact = x >= 2 && x < 18 && y >= 4 && y < 14 ? 140 : 140 / 12;
  links[i] = pitch ** 2 / (1 / contact + pitch / (2 * k));
}
const cfl = Math.max(6 * k * pitch, 5 * k * pitch + Math.max(...links)) * dt / (kg * cp);
assert(cfl <= 1);

function* reconstruct({S, D, H}, flat, start) {
  const transition = knots.map((_, j) => kg * 1000 * H / 100 *
    (flat ? (D[0] - D[3]) * (S[0] - S[j]) / (S[0] - S[3]) : D[0] - D[j]));
  const energy = knots.map((t, j) => kg * cp * (t - 10) + transition[j]);
  const initial = energy[knots.indexOf(start)];
  const T = new Float64Array(count).fill(start);
  const E = new Float64Array(count).fill(initial);
  let supplied = 0;
  for (let step = 0; step <= 1200; step++) {
    if (step % 20 === 0) {
      let solid = 0, liquid = 0, sum = 0, excess = 0;
      for (const t of T) {
        const j = t < 20 ? 0 : t < 30 ? 1 : 2;
        const f = (t - knots[j]) / (knots[j+1] - knots[j]);
        const pct = (1-f) * S[j] + f * S[j+1];
        solid += kg * 10 * pct;
        liquid += kg * 10 * (100 - pct);
        excess += (1-f) * transition[j] + f * transition[j+1];
        sum += t;
      }
      // Stored excess is referenced to 10 °C. Heat supplied starts at zero
      // even if the initial state already contains sensible and transition heat.
      const residual = kg * cp * (sum - count * 10) + excess - initial * count - supplied;
      const massResidual = (solid + liquid) / 1000 - kg * count;
      assert(Math.abs(residual) < 1e-7 && Math.abs(massResidual) < 1e-12);
      yield { mean_C: sum / count, min_C: Math.min(...T), max_C: Math.max(...T),
        solid_g: solid, liquid_g: liquid, bath_J: supplied, excess_J: excess,
        residual_J: residual, residual_kg: massResidual, max_cfl: cfl };
    }
    if (step === 1200) break;
    for (let i = 0; i < count; i++) {
      const x = i % nx, y = Math.floor(i / nx) % ny, t = T[i];
      const surface = i < stride ? links[i] * (bath - t) * dt : 0;
      const difference =
        (x > 0 ? T[i-1] - t : 0) + (x < nx-1 ? T[i+1] - t : 0) +
        (y > 0 ? T[i-nx] - t : 0) + (y < ny-1 ? T[i+nx] - t : 0) +
        (i >= stride ? T[i-stride] - t : 0) + (i < count-stride ? T[i+stride] - t : 0);
      const dq = surface + difference * k * pitch * dt;
      assert(dq >= 0, "Cooling would invalidate the intact inversion");
      supplied += surface;
      E[i] += dq;
    }
    for (let i = 0; i < count; i++) {
      const j = E[i] < energy[1] ? 0 : E[i] < energy[2] ? 1 : 2;
      const fraction = (E[i] - energy[j]) / (energy[j+1] - energy[j]);
      assert(fraction >= 0 && fraction <= 1);
      T[i] = knots[j] + fraction * (knots[j+1] - knots[j]);
      assert(T[i] <= bath);
    }
  }
}

const tolerances = {mean_C: 1e-9, min_C: 1e-9, max_C: 1e-9, solid_g: 1e-9, liquid_g: 1e-9,
  bath_J: 1e-7, excess_J: 1e-7, residual_J: 1e-7, residual_kg: 1e-12, max_cfl: 1e-12};
const maxima = {};
let checked = 0;
for (const start of [10, 20]) for (const flat of [false, true]) {
  const filename = (start === 10 ? "2_2_" : "warm_") + (flat ? "flat" : "split") + ".csv";
  const contents = fs.readFileSync(path.join(process.argv[2], filename), "utf8");
  const [header, ...rows] = contents.trimEnd().split(/\r?\n/);
  assert.equal(header, ["arm,sample,start_C,bath_C,contact,scale,rate,flat,s", ...Object.keys(tolerances)].join(","));
  assert.equal(rows.length, 122);
  for (const [arm, name] of [["A", "AMF"], ["B", "AMF41"]]) {
    let record = 0;
    for (const predicted of reconstruct(samples[name], flat, start)) {
      const row = rows[(arm === "A" ? 0 : 61) + record].split(",");
      const prefix = [arm, name, start, bath, 140, 2, 2, flat, 10 * record];
      assert.deepEqual(row.splice(0, prefix.length), prefix.map(String), filename);
      assert.equal(row.length, Object.keys(tolerances).length);
      for (const [key, limit] of Object.entries(tolerances)) {
        const raw = row.shift();
        assert(raw.trim() !== "");
        if (key.startsWith("residual_")) assert(Math.abs(Number(raw)) < limit);
        const error = Math.abs(Number(raw) - predicted[key]);
        assert(error < limit, [filename, name, record, key, raw, predicted[key]].join(" "));
        maxima[key] = Math.max(maxima[key] || 0, error);
      }
      record++;
      checked++;
      if (record === 61) console.log(filename, name, JSON.stringify(predicted));
    }
    assert.equal(record, 61);
  }
}
assert.equal(checked, 488);
console.log("PASS", checked, "ledger rows, maximum absolute errors", JSON.stringify(maxima));
