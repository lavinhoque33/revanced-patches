# RVX Runtime 1.0.0

<!-- Modified by lavin33, 2026-12-04. -->

RVX Runtime is a shared companion for supported root installs of RVX YouTube and YouTube Music. This module contains the
companion only; it does not contain, patch, or mount either YouTube app.

## Install

1. Repatch with a bundle that includes RVX Runtime support. Patches v1.68.0 and older do not use RVX Runtime.
2. Install the patched app using your Manager's root/mount installation method, keeping the original app package and
   signing identity. This module does not enable Runtime for re-signed or non-root installs.
3. [Download the runtime ZIP][module], flash it in Magisk or KernelSU and reboot. Accept updates in the same
   root manager. Check **RVX → Miscellaneous → RVX Runtime** in each patched app.

[module]: https://raw.githubusercontent.com/lavinhoque33/revanced-patches/runtime/rvx-runtime-1.0.0.zip

If your YouTube or YouTube Music root module already includes RVX Runtime, you do not need this standalone module.
All three modules share one companion. Disabling a module does not remove the companion. On removal, the last dependent
module removes only the companion installation managed by the modules; an independently installed copy is left alone.

## Features

- **Music:** Enable Jam queue sharing, restart Music and pair the official
  [Jam Layer app](https://github.com/AgentKosticka/Jam-Layer/releases). The approval prompt names
  `com.lavin33.rvx.runtime`. This module does not include Jam Layer.
- **YouTube:** If the video delay patch is included, open **Configure automation** from the runtime status dialog.
  Follow its instructions to grant Tasker or MacroDroid access. Keep the token private. You can rotate or revoke
  it there at any time. No token is needed to change the delay manually.

## Source and verification

- [Corresponding source](runtime-source-1.0.0.tar.gz)
- [Detached ZIP signature](rvx-runtime-1.0.0.zip.sig)
- [Signing certificate](runtime.pem)
- [Changelog](changelog.md)

Check the certificate fingerprint before using its public key to verify the ZIP:

```sh
openssl x509 -in runtime.pem -noout -fingerprint -sha256
openssl x509 -in runtime.pem -pubkey -noout > runtime-public.pem
openssl dgst -sha256 -verify runtime-public.pem -signature rvx-runtime-1.0.0.zip.sig rvx-runtime-1.0.0.zip
```

Expected SHA-256 fingerprint (case and separators may differ):
`e3f986bce143df860c272abf137a0dbcf70e11064efbb8189f35537d8543eb68`.
