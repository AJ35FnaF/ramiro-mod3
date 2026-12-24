# Ramiro 3.0 (Fabric, Minecraft 26.4.1, Loom 1.19.7)

**Status:** syntax-checked, math generator tested. NOT compiled against Minecraft or run in game.

## Build and install
`gradle compileJava compileClientJava`, then `gradle build` (JDK 25, Gradle 9.8.0),
or run the included GitHub Actions workflow. Server and every player need the same jar plus Fabric API.
**Upload:** put the *contents* of the project in a new, empty GitHub repository (under 100 files),
including `.github` and `ramiro-resourcepack.zip` (do not unzip it). If the build fails, download the
`build-log` artifact. To change the skin, replace the PNG inside that zip.

This source replaces the whole project: merge any local edits you made. Back up the world first.

## Role commands (operator level 2)
- Give: `/ramiro <player>`
- Remove: `/ramiro <player> clear` (removes books, extra health and flight)

## Controls (3.0)
- `+`: choose Books or Wheel mode. `R`: ability wheel (wheel mode). Fn keys cannot be bound.
- Wheel: up to 3 = jump + flight + one, or two strikes (first = right click, second = left click). Empty hand.
- Jump: active while equipped. Flight: double-tap jump (wheel) or use the book.
- Telekinesis: click grab/release, sneak + click throws. Possession: sneak leaves.
- Morph: click a target; click at nothing to revert; sneak + click uses enderman/blaze/ghast/creeper power.

## Resource pack SHA-1
Current pack: `355e9e44d21732b053ecc3774bcf549a39ad4beb`
- Windows: `certutil -hashfile ramiro-resourcepack.zip SHA1`
- PowerShell: `Get-FileHash ramiro-resourcepack.zip -Algorithm SHA1`
- Linux: `sha1sum ramiro-resourcepack.zip` / macOS: `shasum -a 1 ramiro-resourcepack.zip`
- What players download: `curl -L "YOUR_LINK" | sha1sum` (must match)

Set `resource-pack-sha1=<hash>` in `server.properties` and restart. Hash the exact file you upload:
a zip rebuilt by Gradle can have a different hash. The skin is
`assets/ramiro/textures/entity/ramiro_skin.png` inside the zip (`pack.mcmeta` stays at the zip root).

