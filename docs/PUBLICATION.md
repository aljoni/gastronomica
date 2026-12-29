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

## Maintain the offline kit

For a study with a self-contained reader, reproduce the HTML and compare it to the committed reader. Enter the public commit, title, protocol filename, figure and reader SHA-256 in [studies.json](studies.json). Use [offline.py](../tools/offline.py) to assemble the archive in a new location. Review all extracted members before updating the tracked ZIP and checksum.

```sh
out=$(mktemp -d)
python3 -IB tools/offline.py --write "$out/inspectors.zip"
unzip -l "$out/inspectors.zip"
```

After review, copy the new kit to `docs/Gastronomica-inspectors.zip`, run `shasum -a 256 docs/Gastronomica-inspectors.zip > docs/inspectors.sha256` and repeat both catalogue checks. Compression-library differences can change ZIP bytes. The comparison checks decompressed files against the originals. Inspect each reader offline with a keyboard and small and large viewports. Ensure the reader identifies the experiment, quantities, units and any interpolation. Keep scientific restart states separate from reader snapshots.
