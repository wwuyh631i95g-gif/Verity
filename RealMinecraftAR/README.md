# BlockWorld AR V5 — real-room object cutout and placement

BlockWorld AR is an Android camera-overlay sandbox with a Minecraft-style hotbar. V5 adds a reusable cutout tool so the player can turn a photograph of almost any visible object into an inventory item and place it back into the camera scene.

## V5 object workshop
- Tap **✂ ВЫРЕЗАТЬ** to take a still photo from the rear camera.
- Trace the object boundary with one continuous finger gesture. The app keeps the area inside the outline and makes the rest of the photo transparent.
- Give the cutout a name. It is saved locally as a transparent PNG and appears in the **ВЫРЕЗКИ** tab and hotbar.
- Select an inventory cutout and tap in the camera view to place it at the selected world distance.
- Tap a placed cutout again to pick it back up into the inventory.
- Cutouts and placed items are stored on the phone and remain after closing the app.

The lasso works for arbitrary shapes and objects because the player draws the boundary. It is not automatic AI object recognition: very detailed edges may need a careful finger trace. A placed cutout is a camera-facing 2D image plane, not a fully reconstructed 3D scan of the object.

## Existing sandbox features
- Rear-camera live view with block placement and removal.
- 40 selectable block types, 10 voxel-style mobs, hearts, hunger and XP.
- Friend-name markers and a 9-slot hotbar.
- Approximate camera-relative world coordinates using the compass/rotation sensor and detected steps.
- Local save data; the object workshop and world inventory do not require Internet access or a server.

## Permissions
Only CAMERA is requested. Motion/step sensors do not require a runtime permission. The app does not request location, microphone, contacts, storage, Bluetooth or Internet access.

## Tracking limits
This compatibility build does not depend on ARCore or Google Play Services for AR. It uses the phone's compass/rotation sensor and step detector to estimate heading and walking displacement. This is not visual SLAM: step estimates can drift, compass readings can be affected by nearby metal/electronics, and cutouts are not perfectly locked to surfaces or hidden behind real furniture. The pasted cutout follows the app's approximate world coordinates and remains available in the local world.

The 3D voxel mobs are original cube-based drawings, not official Minecraft models or textures. Friend tags are local markers, not real-time multiplayer. The local world is stored on the phone.
