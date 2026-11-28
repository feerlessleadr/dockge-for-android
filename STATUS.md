# STATUS (2026-11-28)

**Phase:** v0.2.5 is on PR (add-instance two-step flow, AppDialog, Diagnostics header). v0.2.4 is the last published release. Not yet looked at on a device.

## Done
- M0 to M7, 0.1.x; safe Dockge self-update, Update all per server, instance list with inline stacks, live update status, Downbeat-style dark theme, header cards and floating bottom bar (0.2.0 to 0.2.4). Details: docs/progress.md, docs/releases/.
- This session (uncommitted): `InstanceEditScreen` (step 1 server, step 2 sign-in, "Sign in later"), shared `AppTextField` and `StepBar` in `Components.kt`, list sign-in dialog uses `AppTextField`.

## Next action
- Owner: look at Add instance on the phone (new flow, light and dark, 2FA step if available). Then say "ship 0.2.5" to commit, PR, merge and tag.
- Dialogs (AppDialog) and Diagnostics are restyled too (uncommitted, with the add-instance flow).

## Open questions
- Report the Dockge updater defects (compose name conflict; rollback treats HTTP 304 as failure) to Aerya? Not filed; host paths would be redacted.
- Should the Dockge stack's Restart, Stop and Down buttons be blocked or warned? Still offered.
- TOTP seed storage: not implemented; ask before ever doing it.

## Not yet verified on a device
- The new add-instance flow; the 0.2.4 floating bar against the gesture area; resume of the live Dockge update watch; linked-server counts on cpai.
- v0.2.4 release workflow run was not checked yet (say "check the release run").
