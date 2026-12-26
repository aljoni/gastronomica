# Reporting a security concern

Use [GitHub private vulnerability reporting](https://github.com/aljoni/gastronomica/security/advisories/new) for this repository. Sign in to GitHub or visit [Security advisories](https://github.com/aljoni/gastronomica/security/advisories) and select **Report a vulnerability**. Keep the details out of public issues, pull requests and discussions. If the form is unavailable, open an issue requesting restoration of the private contact channel without including sensitive details.

Include the affected commit and component, platform, source of the inputs, a minimal redacted reproduction and the impact. Remove credentials, private recordings and identifying paths. If a secret was exposed, revoke it through the issuing service. The maintainer can coordinate a fix, regression test and disclosure timeline privately with the reporter.

Reports are welcome for the current default branch. Include version information for problems found on other revisions. There is no guaranteed response window or separate long-term support branch.

## Trust boundaries

- Build scripts, Gradle tasks, plugins and research scripts execute code with your permissions. Review dependency changes and untrusted patches before running them.
- Treat scenarios, ingredient files, checkpoints and recordings as trusted inputs. Scenarios can read files and write outputs. Inspect unfamiliar inputs in a restricted scratch environment. Limits and CRCs detect some damaged records. They cannot authenticate a file.
- Lab launches a local Java worker on macOS. The developer build uses an ad hoc signature and is not notarised. Build from trusted sources and review exports before sharing.
- The Windows and Linux clients use a bundled Java runtime and native OpenGL bindings in one process. Verify the package and extract into a new directory. Do not add third-party files to the library folder. Review driver failures and saved data separately.
- Report numerical discrepancies as reproducibility issues unless they also cross a security boundary. Gastronomica cannot assess real-world food safety or microbial risk.
