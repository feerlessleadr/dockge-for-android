# Progress log

## 2026-11-05
- Registered project, initialised repo, cloned reference fork.
- Pushed initial commit, added pr.yml and release.yml. Protection and secrets pending owner approval.
- Applied branch protection on main (PR + build-and-test, admins enforced).
- Created release keystore and set 4 repo secrets via local script (passwords typed in terminal only).
- Phase 0: three source readings merged into docs/dockge-api.md (PR). Gaps and companion options listed at the top. Waiting for owner approval.
- Owner approved plan. Wrote docs/architecture.md and docs/build-plan.md (M0 to M7). Nothing verified on a real instance yet.

## 2026-11-05, M0 scaffold
- Gradle project (AGP 9.4.1, Kotlin 2.4.21, Compose BOM 2026.09.00, Gradle wrapper 9.8.1), copied the wrapper and version catalog pattern from the owner's other app. Package `com.feerlessleadr.dockge`, minSdk 26, targetSdk 36, compileSdk 37.
- Release signing from `SIGNING_*` env vars; `-PversionName` and `-PversionCode` from the release workflow. A release build without the key fails unless `-PallowDebugSigning` is passed.
- Verified locally (Windows, JBR 25): `assembleDebug testDebugUnitTest` passes; `assembleRelease -PallowDebugSigning -PversionName=0.1.0 -PversionCode=100` succeeds and `output-metadata.json` shows versionName 0.1.0, versionCode 100.
- NOT verified: the app has not been launched on an emulator or phone; CI run on a real Gradle project (this PR is the first); the signed release path (needs a tag).
- `.gitattributes` forces LF on `gradlew` so Linux CI can run it.
- In PowerShell, quote `-P` arguments that contain dots (`'-PversionName=0.1.0'`), otherwise the argument is split.

## 2026-11-05, M1 (branch m1-api-login)
- Added: `BaseUrl` (https-only validation), `DockgeSocket` interface and `SocketIoDockgeSocket` (Socket.IO Java client 2.1.2, websocket transport, no Origin or endpoint header), `AuthApi` and `AuthParser`, `InstanceSession` (token login on every connect, password then 2FA code, token-only storage), `KeystoreTokenVault` (AES-GCM Keystore key, instance id as associated data), a debug-only read-only screen (connect, sign in, list stack names).
- Verified: 31 unit tests pass locally (login state machine incl. 2FA, revoked token, reconnect, rate limit, sign out; parsers; URL validation). Debug and release (R8) builds succeed. The test server answers an unauthenticated Socket.IO handshake (engine.io v4, websocket upgrade offered).
- NOT verified: a real login with and without 2FA; the Socket.IO Java client against the server's protocol on a real connection; Keystore vault on a device; release APK at runtime (R8 rules untested at runtime).
- Emulator note: the Android emulator on this PC cannot resolve the internal test host (host DNS for the internal zone is not used by the emulator, `-dns-server` did not help, the image has no root for a hosts entry). Live checks go on the owner's real phone (WireGuard).
- Deviation from docs/architecture.md: the vault stores ciphertext in SharedPreferences, not DataStore (synchronous reads, nothing else needed in M1).

### M1 live check (2026-11-05, owner's real phone, debug build, isolated test VM instance)
- Verified by the owner: address accepted; password then TOTP login accepted; state reached "connected" and the stack count and names appeared; a wrong password and a wrong code each showed the matching error.
- Still NOT verified: token login after an app restart or reconnect (loginByToken on a live server), a revoked token on a live server, rate-limit message on a live server, Keystore vault behavior after reboot, release (R8) APK at runtime, instances without 2FA.

## 2026-11-06, M2 (branch m2-instances)
- Owner reported after M1 that the server URL and credentials were gone after closing the app. Cause: the M1 debug screen did not save the address, and the password is never stored by design (only the session token is). M2 fixes the part that was a gap: instances (name, color, address) are now saved on disk and reconnect with their saved token when the app starts.
- Added: `Instance` and `PrefsInstanceStore` (JSON in SharedPreferences, committed before returning), `InstanceRepository` (validation, add, edit, delete; changing the address deletes the saved token so it is never sent to another server; delete removes the token), `SessionManager` (one session per instance, follows the repository), `AppContainer`/`DockgeApp` (sessions start when the process starts), instance list with status, add/edit screen with color picker and delete confirm, sign-in dialog (password, then code), Retry connection, Sign out. The M1 debug screen is removed.
- Verified: 49 unit tests pass (repository persistence and validation, token handling on edit and delete, session manager with several instances, add, delete, rename, address change, reconnect, sign out). Debug and release (R8) builds succeed.
- NOT verified: the screens on a device; persistence after closing the app and rebooting the phone; reconnect after losing the network; two live instances at once; Keystore token after a reboot.
- Reconnect uses the Socket.IO library's built-in backoff (1 s growing to 30 s); the card shows "Can't connect" with the reason while it retries, and Retry rebuilds the socket.

## 2026-11-09, M3 (branch m3-stacks)
- M2 (PR 6) merged after the owner tested it on a real phone: saved instances, list with status, reconnect after closing the app and rebooting.
- Added (read only): `Stacks.kt` (typed `Stack`, `ServiceStatus`, `ContainerInstance`, `StackDetail`, `StackParser` for the pushed `stackList` and the acks of `serviceStatusList` and `containerInstances`), `StackListStore` (listens before login, keeps the last pushed list), `StackDetailLoader` (the two read-only calls together), `SessionManager.stackLists`, `Uptime`/`PortFormat`/`containerViews()` (join container with its service start time, simplify ports, fall back to the container's own ports), screens: instance card shows "N stacks, M running" and opens the stack list; stack list with search and status; stack detail with state, health, image, uptime and ports per container, refreshed every 10 s and by pull-to-refresh. M1's name-only parser removed.
- No write call exists in the app: nothing sends start, stop, restart, down or update yet (M4).
- Verified: 64 unit tests pass (parsers on samples from the fork's source, formatting, store, loader, manager); debug and release (R8) builds succeed.
- NOT verified: the screens on a device; payload shapes against a live server (parsers are written from the fork's source, so a real capture may show differences, for example in `startedAt` or the container `ports` string); behavior with many stacks; external or unmanaged stacks on a live server.

### M3 fixes after the owner's phone test (2026-11-09)
- Owner added their production instance, which has other Dockge servers linked to it (federation). Bug: the app kept flipping between the stack counts of the linked servers. Cause: every pushed `stackList` was treated as the instance's own list, but a federated instance pushes one list per server, stamped with an `endpoint`. Fix: lists are stored per endpoint (`ServerStacks`), named from the pushed `agentList` and marked offline from `agentStatus`; the instance card shows the total ("N stacks on K servers, M running"); the stack list is grouped by server when there is more than one; detail calls pass the server's endpoint. Tests reproduce the overwrite.
- Owner also reported: after the screen was off and on again the app showed a connection timed out / websocket error until it was closed and reopened. Root cause NOT confirmed (no logs). Likely causes handled: (1) after a reconnect the token login could time out once and the instance then stayed "failed" forever (no retry): it now retries with growing delays (2 s up to 30 s, 6 tries) and a new connect event restarts that; (2) a socket left half dead by the sleep: when the app comes to the foreground (`MainActivity.onStart`) and when a network becomes available, connected instances are checked with a 5 s token login and any that do not answer, and any not connected, get a fresh socket (not if the socket was opened less than 10 s ago, and not instances waiting for a password or code). Needs the owner's re-test; if it still fails the next step is to capture the error text shown on the card.
- Verified: 79 unit tests pass (including 7 new recovery tests and federation tests); debug and release builds succeed. NOT verified on a device: both fixes.

### 2026-11-09, second round after the owner's re-test of the M3 fixes
- Owner report: (1) counts on the main screen still jump, and the stack list is one list, not grouped by server, and misses stacks of the linked servers; (2) after the screen was off, both instances showed "Can't connect: websocket error"; the main one recovered within seconds, the test VM took 10 to 20 s; on a second try both recovered fast.
- Federation: NOT fixed yet, cause unknown. The parser follows the web UI's own logic (the pushed `stackList` carries `endpoint`, empty for the instance itself), so either the installed build was older than the fix or the pushes do not look as assumed. To stop guessing: debug builds now keep an in-memory diagnostics log per instance (instance card menu > Diagnostics: state changes, `stackList` endpoint and count and first names, `agentList` keys, `agentStatus`, first sighting of other event names; never bodies, tokens or passwords), and the instance list shows the build id. Also removed a filter that dropped a server's list when `agentList` did not contain the same key.
- Mistake found and fixed: the "network came back" recovery from the previous round was never actually wired in (a scripted edit did not apply and I did not re-check that file). It is now (`DockgeApp`): when the default network changes, instances that are not connected get a fresh socket (not if opened in the last 2 s). Reconnect backoff cap lowered from 30 s to 10 s. The 10 to 20 s wait on the test VM fits the old behavior (a socket younger than the 10 s grace was left to the library's backoff).
- Verified: 81 unit tests; debug and release builds. NOT verified on a device: any of this.

### 2026-11-10, owner verified build 0f3d863 on a device
- Owner report: both bugs fixed. No connection error after the screen is off and on; the main screen and the detail screen show the linked servers and their stacks.
- Diagnostics evidence: the federated instance pushes one `stackList` per server every 10 s, each with its own `endpoint` ("" for itself, `host:port` for linked ones; 34, 18, 2 and 4 stacks), plus `agentList` with the same keys and `agentStatus` online per linked server. So the endpoint-keyed design matches the real server; the earlier symptom came from the older installed build that was missing the fix.
- After a screen-off the socket still fails once with "websocket error" (stale connection), but the app now logs `recover: not connected, rebuilding` on return and is connected and logged in within about 1 s. The owner no longer sees an error.
- M3 is verified by the owner; PR 7 awaits the explicit merge instruction.

## 2026-11-10, M4 (branch m4-actions)
- M3 (PR 7) merged after the owner verified it on a device. Owner created the disposable stack `whoami` on the isolated test VM instance for M4 tests; actions are never run on production.
- Added: `data/StackActions.kt` (`StackAction` Start/Restart/Stop/Down = `startStack`/`restartStack`/`stopStack`/`downStack`; `ContainerAction` Start/Restart/Stop = `containerInstanceAction`; `StackActionRunner` returns a Flow of `ActionState(output, outcome)`), `core/TerminalBuffer.kt` (strips ANSI and control characters, carriage return replaces the line, splits across chunks, keeps the last 64 KiB). `InstancesViewModel` holds the one running or just finished action so rotation and navigation do not lose it. Stack detail screen: action buttons, per-container buttons, confirm dialog, output bottom sheet.
- "up" and "start" are the same server event (`docker compose up -d`), so there is one Start button. Update stays in M5.
- The runner subscribes to `terminalWrite` before sending the call. Outcome is whichever comes first: the ack, the timeout (10 min stack, 60 s container), or the socket leaving its connected generation. The two failure texts say the server may still be running the action.
- Verified: 98 unit tests (runner, container calls, output filtering, timeout, connection loss, terminal buffer); debug and release builds. NOT verified: any action on a real server (see STATUS.md owner test).
- Owner device test of M4 (2026-11-10, test instance, stack `whoami`): Start, Restart, Stop, Down and the container buttons worked and the output sheet showed the compose output. One bug: after returning to the app mid action the detail screen kept "Not connected. Showing the last data." (buttons disabled) until the owner backed out and reopened it. Cause: the detail refresh loop retried only every 10 s and did not react to the connection coming back. Fix: the loop restarts when the connection state changes and retries after 3 s instead of 10 s after a failure. UI only, no unit test (the screen has none); NOT re-verified on a device.

## 2026-11-10, M4 merged, M5 (branch m5-updates)
- M4 (PR 8) merged after the owner's device test of every action on `whoami` and the reconnect fix (detail screen now reloads when the connection returns).
- Added: `api/Updates.kt` (`ImageUpdate`, `ServerUpdates`, `ImageLinks.registryUrl` = port of the fork's `imageRegistryUrl`, `shortDigest`), `StackParser.parseImageStatus` / `parseWatcherEnabled`, `data/UpdateData.kt` (`UpdateStatusStore`: read-only calls per server, keeps the last result when a server fails), `SessionManager.updates` + `refreshUpdates` (refresh once the stack list is known and every 5 min while connected), `StackAction.Update` (`updateStack`) and `ActionOutcome.RolloutPending`, UI on the instance card, stack list and stack detail (update section with digests, image page link, confirm, output sheet).
- Only trustworthy updates are counted: `hasUpdate && no error && not ignored`. If the watcher is off on a server, the app says so instead of "up to date".
- Not built (kept small): per-service update (`serviceAction update`), "update all", auto-update settings, skip-this-release, rollback. All exist on the server (see docs/dockge-api.md part 4) and can follow.
- Verified: 110 unit tests (parsers, link rules, store with failures, 5-minute refresh, rollout-pending ack, busy refusal); debug build. NOT verified: anything against a real server (see STATUS.md).

### 2026-11-12, owner device test of M5 (test instance, stack `whoami`)
- Setup: watcher on in the test Dockge; old tag `v1.11` retagged as `latest`; stack Down then Start; image check run in the Dockge UI.
- Result: the update showed in the app (badge, digests, Image page), Update stack ran from the app, finished "Done", badge went away. Afterwards `latest` and the container are the new image (container recreated at the time of the update). The owner's noted "before" ID was read after the update, so the first comparison looked like "no change"; the image list confirmed the update.
- Watcher calls on the test instance are verified. Still unverified: linked (federated) servers through the production instance, rollout-pending ack, connection loss during Update.
- Owner finding: the update only appeared after force-closing and reopening the app. Known gap: update status is asked at connect and every 5 min, and neither pull-to-refresh nor returning to the app asks again. Fixed in the same PR: update status is asked again when the app comes back to the foreground (`recover()`), when the stack list opens, and on pull-to-refresh in the stack detail. Unit test: recover triggers a status call. NOT re-verified on a device.

## 2026-11-12, M5 merged, M6 (branch m6-notifications)
- M5 (PR 9) merged after the owner's device test, including the fix that update status is asked again on app resume, when the stack list opens and on pull-to-refresh in the detail screen.
- Added `notify` package: `NtfyParser` (JSON lines, only `message` events), `NtfyClient` (streaming GET with `since`, Bearer token, no redirects, publish for the test button), `NtfyListener` (cursor, backoff 1 to 60 s, dedup, state flow), `NtfyController` (validation, saving, service start), `NtfyService` (foreground, `specialUse`) and `BootReceiver`, `AlertClassifier` / `AlertRouting` / `DeepLink` (`dockge://instance/<id>[/stack/<name>?endpoint=]`), `AlertNotifier` (channels, generic lock-screen version), Alerts screen (server, topic, token, switch, permission, connection state, test message, battery button). `MainActivity` is singleTop and turns a tapped alert into navigation to the instance and stack.
- Verified: 135 unit tests (parser, validation, client against a local HTTP server incl. auth header, `since`, 401, redirects, publish; listener cursor, backoff gaps, dedup, restart; classification; routing; deep-link round trip); debug and release (R8) builds.
- NOT verified: anything on a device. Foreground service start and survival after app kill and reboot, the notification permission flow, real Apprise-to-ntfy messages and their exact title text, the tap routing, lock-screen text. Classification relies on the fork's English titles; other languages fall back to a generic alert.

### 2026-11-20, M6 extended: Gotify, all alert kinds, shared pipeline
- Owner runs ntfy and Gotify, both reachable over https with WebSockets, and wants alerts for every configured service and every Dockge notification; update alerts matter most.
- Added: `AlertSource` interface, `GotifyClient` (WebSocket `/stream`, client token header, REST catch-up after the cursor, first run starts now), generalized `AlertListener` (per source token key, optional topic, cursor never moves back), `SourceController` and `AlertSources` (two sources, one foreground service), `AlertDeduper` (same title and text within 2 minutes shown once), alert kinds for every fork notification, exact stack extraction from update alerts, Alerts screen with an ntfy and a Gotify section.
- Fork wording checked in the reference source: image update titles and bodies (`Stack : **name**`), crash loop, healthcheck, backup, self-update, security, cleanup, federation incident titles.
- Verified: 151 unit tests incl. the Gotify client against a local server (token header, catch-up, no replay on first run, refused token); debug and release (R8) builds. NOT verified on a device or against a real Gotify server (WebSocket through the reverse proxy, token handling, real Apprise formatting for Gotify).

### 2026-11-20, M6 pivot: direct watching only
- Owner decision after asking why ntfy and Gotify: watch the instances directly, no notification server. The owner also asked to verify the REST feed.
- Verified in the fork source (not on a live server): `GET /api/monitoring/overview` returns `{ok, data:{backup:{lastTimestamp,ageMinutes,success}, images:{pendingCount,pendingImages}, trivy:{criticalCount,criticalImages[{image,stack,maxSeverity}],lastScanAt,nextScanAt}, crashes[{containerName,containerId,restartCount,windowMinutes,timestamp}], health[{containerName,containerId,stackName,serviceName,healthStatus,action,actionStatus,message,timestamp}]}}`. Auth is `Authorization: Bearer <JWT>` (also `?token=`), admin role required, trusted-proxy and auth-disabled modes need no token. Crash and health events are in memory, 50 max, 24 h. The socket event `instanceHomeSummaryGet` only returns counts. Nothing exists for cleanup, federation or self-update reports.
- Removed the ntfy and Gotify code (still in git history). Added `Monitoring.kt` (parser, `MonitoringClient`), `AlertEngine` (first look silent, per-instance seen keys, per-kind switches, container-to-stack guess), `AlertWatcher` (60 s polls of connected instances, update status listener, per-instance poll status, forgets deleted instances), `AlertController`, and a new Alerts screen (master switch, four kinds, per-instance feed status).
- Verified: 137 unit tests (parser, client against a local server incl. Bearer header and no redirects, engine rules, watcher timing and status); debug and release (R8) builds. NOT verified: anything on a device or a real server (the feed with the app's stored token, foreground service survival, permission flow, tap routing, whether linked servers' events are readable).

### 2026-11-20, M6 device test passed; action sheet redesigned as a static progress screen
- Owner device test of the direct-watching alerts passed on the test instance. Owner request: while an action (especially an update) runs, show a static screen with a progress bar instead of a scrolling log, like the Dockge UI.
- Findings in the fork: the stack update runs `docker compose pull` and then `up -d --force-recreate --remove-orphans` in a terminal (stack.ts), and the web UI shows that terminal at a fixed height; the only real percentage bar in the web UI is the watcher's backup phase. So the app builds its own bar from the compose output.
- Cause of the old scrolling mess: compose redraws its progress block in place with cursor movements; the app strips those, so the text holds the block many times over.
- Added `core/ComposeProgress.kt` (pure parser: takes the last occurrence of each `[+] Pulling 5/12` style counter and of each `Image|Container|Network|Volume <name> <verb>` item, so redraws collapse; layer lines become the detail line; updates fill the bar to half while pulling and to the end while recreating; without counters it uses items against the stack's service and container count; unknown output gives an indeterminate bar) and `ui/stacks/ActionProgress.kt` (fixed-size sheet: bar with percent, phase, up to 8 item rows, one detail line; "Show full output" for the raw text, opened automatically on failure; Done fills the bar).
- Verified: 149 unit tests (12 new, with sample compose output I wrote from compose's known format, not captured from a real run); debug and release (R8) builds. NOT verified: the real compose output on the owner's servers. If the bar or items look wrong, send a screenshot of "Show full output" and the parser gets tuned.

- Owner device check of the progress screen (2026-11-20): "everything looks good". Real compose output was not captured, so the parser stays untested against other compose versions.

## 2026-11-20, M6 merged, M7 (branch m7-release)
- M6 (PR 10) merged after the owner's device tests of the alerts and the progress screen.
- Prepared for 0.1.0: release workflow hardened (tag must be on main, release notes file must exist, signer certificate pinned and checked with apksigner, package and version checked with aapt2, keystore deleted after the build, notes plus checksums published); the PR workflow now also builds the R8 release; release builds signed with the debug key install as `com.feerlessleadr.dockge.rtest` (so the owner can test the minified build next to the debug one); `docs/releases/v0.1.0.md`; README install and first-start sections.
- Verified locally: unit tests, R8 release build with the debug key (no R8 missing-rule warnings), apksigner output format matches the workflow's parsing (v2 scheme line, signer digest line), aapt2 shows the `.rtest` package. NOT verified: the release workflow itself (first run is the real tag), the R8 build at runtime on a phone, the Obtainium install, an Obtainium update over a second tag.
- Needs the owner: the signing certificate SHA-256 (public; read from the keystore locally) to pin in `release.yml`, an R8 runtime test of the `.rtest` build, and "publish it" for the tag.

### 2026-11-20, M7: certificate pinned, R8 build tested on a phone
- The owner read the release certificate SHA-256 from the keystore and it is pinned in `release.yml` (README and release notes show it). Whether the repo secret holds that same keystore is proven by the first tag run, which fails before publishing if it does not.
- Owner tested the minified `.rtest` build on a phone: sign in, Restart, update, alerts and force-close and reopen all work, so no R8 runtime problem showed up in those flows. Not covered: 2FA login, token re-login after a server restart, and flows not tried.

### 2026-11-20, M7: first release run (tag v0.1.0) failed safely at the signature check
- PR 11 merged (046d317) and tag `v0.1.0` pushed on it. The Release workflow ran for the first time: tag-on-main check, release notes check, version computation, keystore restore and the signed R8 build all succeeded (so the repo secrets do hold a working keystore).
- The "Verify signature, version and package" step failed, so nothing was published (no GitHub Release exists). The log shows the APK is v2 signed and its certificate SHA-256 is exactly the pinned `e412acf4...`, so the key is right. The failure was my parser: the newer apksigner on the runner prints `V2 Signer: certificate SHA-256 digest:` instead of `Signer #1 certificate SHA-256 digest:`, so the grep found nothing and `set -e` stopped the step without a message.
- Lesson: the local apksigner (build-tools 36.0.0) and the runner's differ; I had tested the parsing only against the local format. The step now accepts both formats and fails with a clear message when it finds no digest. Tested against samples of both formats.
- Still unexercised on the runner: the aapt2 package and version check, the rename and checksum step, and the release creation. A second failure there is possible; each step is safe (nothing is public until the last one).
- The tag `v0.1.0` points at the commit with the old parser and has no release. It has to be recreated on the fixed commit (owner go-ahead needed) before the workflow can be run again.

### 2026-11-20, M7: v0.1.0 published
- Second run of the Release workflow (tag v0.1.0 on 07d2a72) succeeded in every step: tag on main, notes present, signed R8 build, certificate and package and version checks, rename and checksum, release creation. https://github.com/feerlessleadr/dockge-for-android/releases/tag/v0.1.0
- Published assets: dockge-for-android-v0.1.0.apk (1789038 bytes, SHA-256 0add28609737b1b74a190d0379fafd003576ad33a6cf7b0ee95eff2a44d5b302, equal to the value in the release notes and to the digest GitHub reports) and its .sha256 file. Signer certificate SHA-256 e412acf41461eed0b8980319980ffce60bf6b41b5a973d7b3c7e595a0da1a0f3, equal to the pin. The APK itself was not downloaded or installed by the assistant.
- NOT verified yet: install through Obtainium on the phone, the signed (not debug-signed) build at runtime, and an Obtainium update over a second tag.

### 2026-11-20, 0.1.1: Material 3 redesign and selectable icons (branch m8-design)
- PR 13 merged (docs for 0.1.0). Mockups approved by the owner; spec written in `docs/design.md`.
- Implemented: theme with status colors, shared components (tile, chip, list card, section header), bottom navigation (Instances, Settings; Alerts under Settings), restyled instance list, stack list (search, filter segments), stack detail (filled Update, update card, container cards), progress sheet as a checklist, Settings tab with the icon chooser, two adaptive launcher icons (with monochrome layer) switched through activity aliases. 149 unit tests pass and the debug build succeeds. Not yet looked at on a device: layout, dark mode, the icon switch.

### 2026-11-20, 0.1.1 published
- PR 14 merged (92b9970), then tag v0.1.1 pushed on it. The Release workflow succeeded in every step. https://github.com/feerlessleadr/dockge-for-android/releases/tag/v0.1.1
- Assets: dockge-for-android-v0.1.1.apk (1860242 bytes, SHA-256 2c597142fd6aded74f0d8012a54ca6ae2056c17c18c0a3053827890a8801568c, equal to GitHub's digest) and its .sha256. The assistant did not download or install the APK.
- NOT verified yet: Obtainium update from 0.1.0 to 0.1.1, the icon switch on the owner's launcher.

## 2026-11-27, Dockge self-update from the app (branch dockge-self-update, not committed)
- Owner asked for the update button on the Dockge instance to run the fork's safe self-update instead of the plain stack update (which takes Dockge offline with no backup or rollback). Proposal approved.
- Added `api/SelfUpdate.kt`: `SelfUpdateClient` (`GET /api/watcher/self/status`, `POST /api/watcher/self/update` with the server-reported digest only), `SelfUpdateParser`, `SelfUpdatePolicy` (target image, active and final states, Dockge image detection, stage labels). Interface `SelfUpdateApi` so the session logic can be tested.
- `SessionManager`: status refresh (also with the 5 minute update round and on resume), `startSelfUpdate` (start call plus a 2 s status watch for up to 2 h, ends on a final state seen after an active one, or on a refused start), `selfUpdate` state flow.
- UI: `DockgeUpdateCard` (offer with confirm, stage list while Dockge restarts, final result). The Dockge stack detail shows the card instead of the plain Update button and the watcher's image list. The Updates screen shows the card and leaves the Dockge stack out of the plain update rows.
- Tests: 12 new (parser, policy, target and Dockge image detection, watch: success after offline gap, refused start, no update, no token, unreachable keeps last status). Existing 149 tests unchanged in intent; `UpdateTest` now passes `NoSelfUpdateApi` so the 5 minute round does not wait on the network. Debug unit tests pass (161 total).
- NOT verified: anything against a live dockge-enhanced. Open items are listed in `docs/dockge-api.md` (self-update section).

## 2026-11-27, "Update all" per server (same branch, not committed)
- Added the Update all button to each server's stack list. Targets: managed stacks with a server-reported update on online servers; Dockge-Enhanced stacks excluded on every server. Runs stack updates one at a time through the stack's own update call; a failed stack does not stop the rest; the run stops if the connection drops.
- Tests: 6 new (plan rules incl. Dockge exclusion on linked servers, run order, failure continuation, connection-loss stop). Debug unit tests: 167 pass.
- NOT verified on a device or live server.

## 2026-11-28, Dockge update still counted after its self-update (branch fix-dockge-update-count, not committed)
- Owner report: after a successful Dockge self-update, the main list still showed an update, while the Dockge stack said "updated" with no button. Cause: the watcher's image list still held the Dockge image as pending, and the instance count and stack views read it raw.
- Fix: the Dockge-Enhanced image is removed from every update view (instance count, Updates, stack list, stack detail) through `ServerUpdates.withoutDockgeImages`. After a self-update run ends, the update status is asked again.
- Tests: 1 new; debug unit tests 168 pass. NOT verified on a device.

## 2026-11-28, Instance list shows each instance's own stacks inline (same branch, not committed)
- Owner's request after adding each Dockge individually: the hub no longer lists linked stacks. Each instance expands (chevron) to its own stacks, with status and update chips; tapping a stack opens it. Counts, Updates, the stack list and Update all are restricted to the instance's own stacks.
- Expansion state is held in memory, so it resets on rotation.
- Debug unit tests: 168 pass. NOT verified on a device.

## 2026-11-28, instance card width and linked-server update counts (branch fix-instance-card-width, not committed)
- Owner device test of 0.2.1: (1) instance card text cut off when an update chip is shown; (2) new instance `cpai` showed "Updates 2" and an update notification, but its Updates filter listed no stacks.
- (1) Cause: the chevron, status tile, update chip and menu button left the name and address almost no width. Chevron and menu buttons are smaller, the chip sits under the status text, and the status line drops "Connected ·".
- (2) Likely cause (from the code, not confirmed on the device): the stack list's Updates count and the update alerts still summed linked servers' updates, while the list shows only the instance's own stacks. Both now use the instance's own endpoint only (`StackListScreen`, `AlertWatcher`). If `cpai` has no linked servers, this is not the cause and the Diagnostics screen (debug build) is the next step.
- Debug unit tests: 168 pass. NOT verified on a device.
- Owner confirmed (2026-11-28) that `cpai` has linked servers, so the linked-server update counts explain the empty Updates view. The fix itself is still not looked at on a device.

## 2026-11-28, Dockge update visible on the main list (same branch, not committed)
- Owner report: the web shows an update for Dockge on `pveserver`, the app shows none. Since 0.2.1 the Dockge image is hidden from the watcher-based counts, and the Dockge update appeared only on the Updates screen and the Dockge stack's detail card, so the main list, its banner and the instance chip showed nothing for a Dockge-only update.
- Fix: the instance chip, the banner and the Updates screen count the Dockge update too (`InstanceRow.updateTotal`). The Dockge update is shown whenever the server says `updateAvailable`, even without a usable image digest (the button is then disabled with a note). If the update status cannot be read (for example a refused login), the instance card says so.
- NOT confirmed which of these applies to `pveserver`: it may also be a failed status read, which the card now reports. Debug unit tests: 168 pass. NOT verified on a device.

## 2026-11-28, Update all shows the same progress screen as a single update (same branch, not committed)
- Owner report: Update all showed only "Now: <stack>" and "Running". The run now streams each stack's compose output into `UpdateAllState.output`, and a bottom sheet (`UpdateAllSheet`) shows, for the stack being updated, the same progress bar, phase, checklist and "Show full output" as a single update (`ActionProgressContent`). Finished stacks are listed under it with their result. "Hide" keeps the run going; a "Show progress" button brings the sheet back, and the sheet reopens when the run finishes.
- The bar has no expected item count per stack (it relies on compose's "Pulling n/m" counters), so it can stay indeterminate for stacks that print none.
- Debug unit tests: 169 pass (1 new for the streamed output). NOT verified on a device.

## 2026-11-28, Dockge update not shown on the Dockge stack: card logic redone (same branch, not committed)
- Owner report: opening the Dockge stack in the app shows no update, although the web shows one. Re-read the web code (`WatcherUpdatesTab.vue`, `Layout.vue`): the web reads `GET /api/watcher/self/status`, calls `POST /api/watcher/self/check` when its Updates tab opens, and starts the update with `POST /api/watcher/self/update {targetImage: ghcr.io/<repo>@<remoteDigest>}`. The app already did the status read and the start; it never did the check.
- Bugs found in the app (0.2.1): (1) `DockgeUpdateCard` showed a finished earlier run ("Dockge was updated.") before the update offer. The server keeps the last run until the next one, so after the first successful update every later update was hidden and had no button. (2) The Dockge stack was recognised only after the update status had loaded and only by a container image match; the second test read the already filtered image list, so it could never match. An unrecognised Dockge stack looked like an ordinary up-to-date stack.
- Fixes: an available update always comes first, the earlier run is a note under it; the card shows when the server last checked, the server's own error, and a "Check now" button; the app asks the server to check when the Dockge stack opens, on pull-to-refresh and on "Check now". The Dockge stack is recognised by its name in the server's image list, or by a container with the Dockge image or the server-reported container name, with the default repo `aerya/dockge-enhanced` when the status is not known. The stack list and the instance tree show an Update chip on the Dockge stack when the server reports an update.
- Debug unit tests: 171 pass. NOT verified on a device.

## 2026-11-28, resume watching a Dockge update in progress (branch resume-dockge-update-watch, not committed)
- The Dockge update runs on the server, so it finishes without the app. The app's live view only ran when this process had started the update. `SessionManager.resumeSelfWatchIfNeeded`: when a status read shows an update in progress that the app is not watching (app closed or restarted meanwhile), it polls again until the server reports an end. Debug unit tests: 172 pass (1 new). NOT verified on a device.
- Same day: owner's `pve-small` update stayed on "Downloading the new image" with "Not connected" for minutes. The app could not read more because Dockge was unreachable; the container list showed a `created` container named `<id>_dockge-dockge-1` next to the running one (compose mid-replace, an inference). Diagnosis is by host commands (updater container `dockge-enhanced-updater-<id>`, label `io.dockge-enhanced.self-update=true`, status file `<data dir>/self-update/status.json`); cause not yet known.

## 2026-11-28, backup wording of the Dockge update corrected (branch resume-dockge-update-watch, not committed)
- Cause: the card and the confirm dialog always said "Dockge backs up its data first". The server's backup provider can be `restic`, `zerobyte` or `external`; with `external` the server skips its backup stages (the `pve-small` run shows backup, verify-backup and prune-backup as skipped), so nothing was backed up.
- Fix: the app reads `selfUpdateSettings.backupProvider` from the status and says what the server will do (Restic or Zerobyte backup with a check, "No backup is taken" for external, or "not reported, make sure you have a backup"). The rollback sentence now says the server "tries to restore" the previous version, since the rollback can fail (it did on `pve-small`).
- Debug unit tests: 173 pass. NOT verified on a device.
- Found on `pve-small` (2026-11-28), reported to the owner, not yet filed upstream: the updater's Compose step failed with a container-name conflict, and its rollback treated Docker's HTTP 304 (already stopped) as a failure. Details in the owner's status file; host paths must be redacted before anything is filed.

## 2026-11-28, Dockge update card stayed on "Waiting for Dockge to be healthy" for minutes (branch resume-dockge-update-watch, not committed)
- Owner's `pve-small` status file: the server's health-check stage lasted 22 s (20:49:50 to 20:50:13 UTC). The update itself was fast; the 5 to 10 minutes was the app showing an old status (the card did not show "waiting for Dockge to answer", so reads were succeeding earlier; it caught up at about the app's 5 minute refresh). The exact reason the live polling stopped is not identified. The Docker health check (interval 60 s, 3 minute limit in the updater) was not the bottleneck, so no healthcheck override is needed.
- Fixes: the Dockge stack screen and the Updates screen re-read the status every 3 s while the server reports an update in progress, whoever started it (`resumeSelfWatchIfNeeded` also restarts the session watch); a run's end forces a fresh server check, so the "update available" flag clears; start refusals ("already running", "no update", "sign in") moved to `SelfUpdateState.notice`, because the next status read used to erase them within seconds.
- Debug unit tests: 173 pass. NOT verified on a device.

## 2026-11-28, Downbeat style: dark theme rules, header cards, floating bottom bar (branch downbeat-style-theme, not committed)
- Owner request after looking at Downbeat's design. Read Downbeat's `AppTheme.kt`, `ThemeSettings.kt` (`ColorMath`), `FloatingNavBar.kt` and its header card, and adapted them here. Nothing in Downbeat was changed.
- `ui/theme/ColorMath.kt` (port, no music parts), dark scheme generated from the brand blue, `surfaceTint` transparent; `ScreenHeader` card with optional icon; floating `AppNavigationBar`.
- Tests: 5 new in `ColorMathTest` (contrast 4.5, 7 and 3 over 72 hues in both modes, faint dark surfaces, saturated accents). Debug unit tests: 178 pass. NOT looked at on a device: compare light and dark side by side, and check the bar against the gesture area and the "Add instance" button.
