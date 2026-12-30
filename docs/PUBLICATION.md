# Publishing a scientific checkpoint

[Project](../README.md) · [Research index](RESEARCH.md) · [Reproduction and citation](REPRODUCE.md) · [Contributing](../CONTRIBUTING.md)

## Which version do I need?

| Reference | Purpose |
| --- | --- |
| `main` | Project entrance, library baseline, research catalogue, download links and verification tools. |
| `research/…` | Scientific editions. Use the commit in the index for a specific finding. Some programmes advance in parallel. |
| `visualisation/…` | Scientific artwork with its own inputs, assumptions and presentation choices. |
| `release/…` | Application engineering and qualification. Use [published tags and release assets](https://github.com/aljoni/gastronomica/releases) for installations. |

Studio, Core and the studies have distinct versions. The release and pan branches diverged from the public library baseline. XX continues the published XIX edition and XXI continues XX. A full scientific branch contains its own source, so checking out a pinned revision also selects the relevant library. A change in interpretation belongs in a new entry with a link to the earlier evidence.

## Procedure for maintainers

1. **Investigate privately.** Start from a known revision. Record the question, units, domain, sources, assumptions, calibration and withheld observations. Set acceptance criteria before interpreting the primary runs.
2. **Verify.** Recompute the historical controls and new cases, including rejected states. Report local and global balances, refinement, restart and branching where relevant. Keep failures and uncertainties. Separate analytical and numerical checks from independent physical validation.
3. **Review separately.** Ask another reviewer to challenge both the science and the publication inventory. Document disagreements. Identify AI-assisted passes as such. Check permissions before redistributing data, third-party code or imagery.
4. **Teach and preserve.** Prepare an accessible guide, worked example, exact inputs, tool versions, fresh-output commands and references. Generate any inspector from those outputs. Preserve a complete private checkpoint on independent media. Restore and rerun from a separate copy.
5. **Prepare a public edition.** Obtain explicit permission to publish. Inspect ancestry and select a suitable public parent. Export only reviewed files from the science record. Compare their bytes and explain any redaction, formatting or packaging differences. Exclude private Git ancestry, recovery archives, host details and unpublished clients. Keep a private mapping. Check commit and tag identities, paths, contents, generated files, archive members, image metadata and logs. Use a local redacting secret scanner. Stop affected publication on any credible exposure, notify the owner privately and retain the evidence securely.
6. **Publish the qualified research.** Verify the staged inventory, licences and attribution. Test a clean export, review the exact diff and recheck current remote references. Use an ordinary new branch or an approved fast-forward. Never depend on private objects in public instructions. Verify a fresh anonymous checkout before promoting the link.
7. **Index and verify.** Add the study in sequence to [RESEARCH.md](RESEARCH.md). Give its question, observation, status, limitation and commit-specific links to source, methods, evidence, verification, reproduction and later corrections. Update links to the appropriate film only when its provenance is established. Review the catalogue, citation file, README and actual release assets. Verify anonymous downloads, reproduce the documented controls and check hosted workflow outcomes. Preserve a final receipt and tested recovery package separately.

## Check the catalogue

Use a full clone of the public repository on `main` with all public branches and tags fetched. Stage intended new files before checking, since the repository checks read Git's inventory.

```sh
git diff --cached --check
python3 -IB tools/check.py
python3 -IB tools/publication.py --history --releases
```

The existing [verification workflow](../.github/workflows/verify.yml) runs the local checks on Linux. They check links and headings, pinned inputs, common private paths, study sequence, the Core version in the citation, download labels and the exact offline archive inventory. When extending a programme, update the expected series in [publication.py](../tools/publication.py). The full-history option resolves catalogue links in Git, compares the offline files to their source and checks for unindexed numbered research branches. Review new programme names manually. The release option makes read-only requests for public GitHub metadata. Neither option posts files, publishes a branch or authorises a release.

## Correct a publication

1. Reproduce the discrepancy at the original revision. Keep the original records, failed cases, releases, tags and downloads intact. Record the case, time, units and implicated viewers or documents. Check the actual output as well as source strings.
2. Separate changes in calculation, interpretation and display. A possible solver defect needs its own investigation before changing results. Preserve the original protocol and report whether any conclusion changes. Group routine navigation, grammar and copy edits in [editorial changes](EDITORIAL.md).
3. For consequential corrections reserve the next unused `GS-YYYY-NNN` heading in [scientific errata](ERRATA.md). Keep it stable. Record date, affected versions and locations, old and revised meaning, evidence, consequences for results and interpretation, remaining affected copies, tests and permanent links to the original and corrective publications. Link the entry from the study in [the index](RESEARCH.md) and from a dated notice in the maintained material.
4. Regenerate derived readers from the corrected source. Give corrected downloads distinct filenames, digests and edition labels. For visual changes test fractional limits, legends against numerical probes, clipping and representative viewport sizes. Compare recorded data and historical reference digests separately from presentation bytes. For applications distinguish maintenance source from qualified packages.
5. Follow the publication procedure above, including explicit authorisation, independent review, inspection of the exact staged files and extracted archives, preservation and anonymous verification. Include this record in the check before reusing a figure or field in a future presentation. Only associate a film correction with a verified on-screen or published discrepancy. Give the title, link, timestamp or section, original wording, correction and impact. Preserve the film.

## Maintain the offline kit

[studies.json](studies.json) pins each original reader and its R2 counterpart. From a full clone, compare the tracked archives against their respective public source files. To rebuild both in a new location run

```sh
out=$(mktemp -d)
python3 -IB tools/offline.py --original --write "$out/first.zip"
python3 -IB tools/offline.py --write "$out/r2.zip"
unzip -l "$out/r2.zip"
shasum -a 256 -c docs/inspectors.sha256
shasum -a 256 -c docs/inspectors-r2.sha256
```

The two checksum files verify the distributed ZIPs. Compression-library versions can affect regenerated ZIP bytes. The builder verifies the extracted bytes against the pinned readers. The publication check also compares the original and R2 observation payloads directly. For a new edition extend the manifest, versioned filenames, reviewed ZIP list and tests together. Retain previous downloads and digests. Check both readers offline with a keyboard at small and large viewport sizes. Keep restart states separate from reader snapshots.
