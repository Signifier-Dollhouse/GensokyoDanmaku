# Player lifecycle, certification spawn and non-spell migration fixes

## Observed failures

- `latest.log`, 2026-10-18 21:41:58 and subsequent respawn retries: `flying_henanman` could not respawn because `GeneralEventHandlers.onPlayerClone` called `eraseActiveDanmaku` on a copied attachment whose `player` was null. Vanilla suppressed the packet exception and aborted respawn.
- The capability's old `onClone(boolean)` signature did not override L2Core's `onClone(Player, boolean)`, so death resource resets were never dispatched.
- At 21:46:27 certification spawn logged `cannot serialize SpellCertificationEntity`; its concrete class lacked `SerialClass`, which L2Serial does not inherit from `ShooterEntity`.
- Non-spell disable/replacement/editor paths only reset the capability marker, leaving the server runtime generating projectiles. Held-fire release used whole-spell cleanup and could interrupt an independent spell card.

## Changes

- Bind the attachment owner when accessed and in the actual clone callback, without waiting for login/tick. Death resets use the existing configured resource defaults.
- Clean up the original player's runtime references as well as the new player's copied combat metadata during death cloning.
- Declare `SerialClass` on the certification entity, allowing the inherited shooter spawn fields to be serialized.
- Route non-spell disable, replacement, editor opening and held-fire release through `SpellContainer.clearActiveNonSpell`. It stops future output, preserves projectiles already in flight, and leaves the independent spell card running.

## Validation and limits

- `python tools/check_player_clone_lifecycle.py`: executes extracted production access/clone/cleanup methods against narrow Java adapters; covers cleanup before first tick, both player entities, death defaults via the base callback, non-death preservation, logout/dimension changes. Also checks concrete shooter subclass serialization declarations.
- `python tools/check_non_spell_toggle.py`: executes production toggle branches, editor close, key release, container cleanup and proxy stop methods with Java adapters. Covers same-card off, replacement and player/spell isolation. Its projectile tick is an adapter, not the Minecraft runtime.
- `python tools/check_packet_registration.py` and `python tools/check_graze_tracking_sync.py`: passed.
- `gradlew.bat jar organizeLang --offline --console=plain --daemon`: passed after the final Java changes.
- No in-game respawn, multiplayer certification spawn or non-spell render verification was performed. Client and server must use the rebuilt jar; live processes retain old classes until restarted.

## Follow-up: certification contact, bullet policy and moving circles

- The same running log reports `fail bomb` at 22:07:19 and 22:08:12, plus `experimental capability grants exceeded`. The old process still logs the previously fixed respawn/spawn failures: it has not restarted onto the prepared jar.
- `CARD` and `DAGGER` are Danmaku API built-ins already exposed by the shared codec and editor. Remove their accidental EXP classification for constant, indexed and random-choice providers. Preserve existing BUTTERFLY and GD giant-shape policies.
- The contact resolver incorrectly called `onPlayerBomb` for every active certification contact. Route contact through the No-Hit gateway before invulnerability, spell-bar and auto-bomb handling. HIT invokes the existing complete defeat/beaten flow. Ordinary novice auto-bomb stays intact.
- Restore the separate manual Bomb and other-spell certification gates. These fail certification without also paying/casting a card. Mark the controller terminal before running defeat/refund side effects so reentrant callbacks cannot change the failure reason or settle twice.
- Certification inherits a simplified tick which bypasses `LivingEntity.aiStep` and never consumes its `lerpSteps` network targets. Consume inherited position/rotation/head targets in the certification client's movement step, using vanilla interpolation helpers. Server movement remains controlled by the certification controller. Project the floating draft after that tick's movement.
- `python tools/check_certification_migration.py` passed: extracted production transitions/contact prefix/manual Bomb/card gate/interpolation/tick/bullet-policy methods with narrow Java adapters. It checks HIT-before-invulnerability ordering, defeat dispatch, reentrant failure idempotence, distinct BOMB/OTHER_SPELL outcomes, ordinary auto-bomb, client target consumption, server movement isolation, card update ordering and API bullet policy coverage. Vanilla interpolation helpers and the beaten effect implementation are adapters here; no actual packet transport, effect rendering or visual circle-follow test is claimed.
- Final `jar organizeLang` build passed in 22 seconds; clone, non-spell and tracked-player adapter checks also passed after these changes.
