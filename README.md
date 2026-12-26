# End Ascended

A Fabric mod for Minecraft 1.21.11 that rebuilds the main End island.

- The island is about 470 blocks across, with crystal fields, cliffs, glowing cracks, blossom trees, floating islets and light pouring over the edge into the void.
- A colossal dragon sits on a citadel in the west and looks down at the arena. The keep under it has a throne hall with loot.
- A broken ring of runes hangs around the whole island.
- You arrive in a canyon. The stair ahead leads up to the arena. The two side doors lead down to a crystal hall under it.
- Twenty standing rings circle the arena, one on each spot where the game opens an End gateway.
- The sky is a nebula with a black hole behind the dragon and a broken ringed planet on the other side.

## The outer islands

They are redone too, endlessly and differently in every world: far bigger islands of five kinds (blossom forests, crystal peaks, dark volcanoes, shattered cliffs and ancient ruins), joined by huge stone bridges. Look for dragon skeletons, a stone hand holding a star, giant swords, temples with loot, crystal towers and ruined ring gates. End cities, ships and gateways work like always.

Outer islands that were explored or pre-loaded before you added the mod keep their old look until you type

    /endascended renew

It explains what will happen. `/endascended renew confirm` does it the next time the world is opened: everything beyond the main island is made again. Anything built out there goes away. The old save files are moved to the `end-ascended-old-outer-islands` folder in the world folder, which you can delete once you are happy. It works in your own worlds without cheats.

The dragon fight works like always: same pillars, crystals, exit portal and gateways.

## Install

1. Install Fabric Loader for 1.21.11 and put Fabric API in your `mods` folder.
2. Get the jar from the **Actions** tab: open the newest green run and download **End-Ascended-jar**. Unzip it and put the jar in `mods`.
3. Turn the render distance up to 16 or more if your PC can take it.

On a server, install it on the server for the island and on each player's game for the sky.

## Worlds where you have already been to the End

The new island only appears by itself in an End nobody has visited yet. For an older world, back it up and then run:

    /endascended rebuild

It needs cheats or operator rights and takes a few minutes. It changes only end stone, chorus and empty space, so pillars, portals and anything built from other blocks stay. `/endascended stop` pauses it.
