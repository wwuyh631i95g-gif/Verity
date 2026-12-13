# Super Bear Adventure — Endless Original Maps (0.3.0)

Android 8.0+ endless exploration build based on the existing BearWorld project. It imports the supplied CheburekSBA ZIP pack and uses the original GLB scenes as repeating world sectors.

## Import

1. Save super_bear_adventure_12.x.x_model_by_chebureksba.zip to the phone.
2. Open SBA Endless Maps and press ИМПОРТ ZIP С КАРТАМИ.
3. Select the ZIP. The app reads the bear GLB and loads map sectors as the player approaches them.

The archive is an external import because this repository build pipeline cannot embed the chat attachment automatically. No network download is needed after the ZIP has been saved to the phone.

## Included

- Connected endless chunk grid. New sectors are generated around the player and distant sectors are released.
- Original map GLBs are loaded lazily from the imported ZIP to limit memory use on mid-range phones.
- Original bear model import and limb swing driven by the existing model node names.
- Touch joystick, camera drag/turn, jump, pause, distance and coin counters.
- Hub World GLB animation clips play when that location is loaded.
- No replacement map is substituted after a successful archive import. A temporary scene is shown only before import.

The supplied models are map/scene assets, not a complete original Super Bear Adventure game project. Most GLBs contain static geometry; only the Hub World file declares embedded animation clips. Player movement, jumping, sector streaming and collectible behavior are implemented in this app shell.