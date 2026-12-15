# Signing the Windows build

Unsigned, every new Sonara installer is "unknown publisher" to Windows: SmartScreen shows
*Windows protected your PC*, and some antivirus engines score the file as suspicious because
nothing vouches for it. An Authenticode signature fixes the publisher name. SmartScreen
reputation then builds up for the certificate rather than starting over with every release.

## What the release does once a certificate exists

`release.yml` signs only when two repository secrets are set:

| Secret | Value |
|---|---|
| `WINDOWS_CERT_PFX_BASE64` | The code-signing certificate and its private key, exported as `.pfx`, then base64 (`base64 -w0 cert.pfx`) |
| `WINDOWS_CERT_PASSWORD` | The `.pfx` password |

With them, the Windows job:
1. During `createDistributable`, signs `Sonara.exe` and every unsigned `.exe`/`.dll` in the app
   image (`desktopApp/build.gradle.kts`). The JDK's own signed files are left alone.
2. Builds the MSI, setup.exe and portable zip from that signed image.
3. Signs the MSI and setup.exe, verifies all three signatures, and fails the release if any
   check fails.

Every signature is RFC 3161 timestamped, so it stays valid after the certificate expires.
Without the secrets nothing changes and the build stays unsigned.

## Getting a certificate

The certificate has to be in the publisher's own name, after the CA checks their identity, so
only the owner can get one. The options that suit an individual open-source developer:

- **SignPath Foundation**: free code signing for open-source projects (signpath.org). The
  certificate is issued to SignPath and the signing runs in their GitHub action, not from a
  `.pfx`. Using it means replacing the "Sign and verify the installers" step with their action.
  SignPath can sign the files inside an MSI as well.
- **Certum Open Source Code Signing**: inexpensive, for individuals in any country. The key
  lives on a card or in Certum's SimplySign cloud, not in an exportable `.pfx`, so CI signing
  goes through their tooling.
- **An OV code-signing certificate** from a commercial CA (SSL.com, Sectigo resellers and
  others). Since 2023 these keys must live in hardware or a cloud HSM; SSL.com's eSigner and
  similar services offer CI signing tools.
- **Azure Trusted Signing**: cheapest per month, but open to individuals only in some
  countries.

An EV certificate no longer skips the SmartScreen warning. Since 2024, EV and OV both build
reputation through downloads.

## Antivirus false positives

- Report each release's installer to Microsoft as a false positive:
  https://www.microsoft.com/en-us/wdsi/filesubmission (choose *Software developer*). Other
  vendors have similar forms.
- The in-app updater installs the MSI directly with `msiexec /qn`. It never runs setup.exe
  (which unpacks the MSI into Temp), PowerShell or a dropped script.
