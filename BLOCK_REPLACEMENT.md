# Block Replacement System

Use [KubeJS](#replace-blocks-in-one-structure-with-kubejs) to change which blocks a specific structure requires. Use [config equivalency sets](#configuration) to allow substitutes when you run out of a required block.

## Replace blocks in one structure with KubeJS

With KubeJS and Blood Magic installed, save this example as `kubejs/server_scripts/mbtool_replacements.js`. It replaces every stone brick block in the tier 3 Blood Altar with mossy stone bricks, even when you have regular stone bricks available.

```js
MbtoolKJSEvents.InitMbtoolStructures(event => {
    const Structure = Java.loadClass('igentuman.mbtool.util.MultiblockStructure')
    const target = 'mbtool:mbtool_structures/blood_magic/blood_magic_altar_3.nbt'

    for (let i = 0; i < event.structures.length; i++) {
        let structure = event.structures[i]
        if (String(structure.getId()) !== target) continue

        const nbt = structure.getStructureNbt().copy()
        const palette = nbt.getList('palette', 10) // 10 is the NBT type for compound tags
        for (let j = 0; j < palette.size(); j++) {
            let state = palette.getCompound(j)
            if (String(state.getString('Name')) === 'minecraft:stone_bricks') {
                state.putString('Name', 'minecraft:mossy_stone_bricks')
            }
        }

        // Rebuild the placement data from the edited palette.
        event.structures[i] = new Structure(nbt)
        break
    }
})
```

Run `/reload` and rejoin the world to sync the updated structures. The altar's materials list should now show eight mossy stone bricks. Removing the script and reloading restores the original requirements. Existing builds in the world stay unchanged.

To adapt the script, change `target` and the two block IDs. Use the full structure ID, including subfolders and `.nbt`. For example, `data/mbtool/mbtool_structures/blood_magic/blood_magic_altar_3.nbt` maps to the ID above.

Each palette entry describes a block state shared by all positions that reference it. The loop changes every matching state and keeps its `Properties`. Choose a replacement the multiblock accepts. A missing block ID can cause the entire structure to be skipped.

## How inventory substitution works

When building a multiblock structure, the tool will:

1. **Check for exact blocks first** - If you have the exact blocks required, they will be used
2. **Look for equivalent blocks** - If you don't have the exact block, the tool will check for equivalent blocks you've configured
3. **Use the replacement** - The tool will place the equivalent block instead, preserving as many block properties as possible (like rotation, facing direction, etc.)

## Configuration

Block equivalency sets are defined in the `mbtool-common.toml` config file under the `[blockReplacementSettings]` section.

### Format

Each equivalency set is a comma-separated list of block IDs that can be used interchangeably:

```toml
blockEquivalencySets = [
    "mekanism:basic_mechanical_pipe,mekanism:advanced_mechanical_pipe,mekanism:elite_mechanical_pipe,mekanism:ultimate_mechanical_pipe",
    "mekanism:basic_pressurized_tube,mekanism:advanced_pressurized_tube,mekanism:elite_pressurized_tube,mekanism:ultimate_pressurized_tube",
    "mekanism:basic_universal_cable,mekanism:advanced_universal_cable,mekanism:elite_universal_cable,mekanism:ultimate_universal_cable"
]
```

### Example Use Cases

1. **Mekanism Pipes**: If a structure requires Ultimate Mechanical Pipes but you only have Basic ones, the tool will use the Basic pipes instead
2. **Thermal Expansion Ducts**: You can define equivalency between different tiers of ducts
3. **Applied Energistics Cables**: Different cable types can be made equivalent
4. **Any modded blocks**: Any blocks can be made equivalent as long as they have the same basic function

### Adding Your Own Equivalency Sets

1. Open the `mbtool-common.toml` config file
2. Add a new line to the `blockEquivalencySets` array
3. List all equivalent blocks separated by commas
4. Use the full mod:block_name format (e.g., `minecraft:stone`, `mekanism:steel_casing`)
5. Restart the game or reload the config

### Example Configuration

```toml
[blockReplacementSettings]
blockEquivalencySets = [
    # Mekanism Mechanical Pipes (all tiers are equivalent)
    "mekanism:basic_mechanical_pipe,mekanism:advanced_mechanical_pipe,mekanism:elite_mechanical_pipe,mekanism:ultimate_mechanical_pipe",
    
    # Thermal Expansion Ducts
    "thermal:fluid_duct,thermal:fluid_duct_windowed",
    
    # Applied Energistics Cables
    "appliedenergistics2:fluix_glass_cable,appliedenergistics2:fluix_covered_cable,appliedenergistics2:fluix_smart_cable",
    
    # Custom equivalency - different stone types
    "minecraft:stone,minecraft:cobblestone,minecraft:stone_bricks"
]
```

## Important Notes for Inventory Substitution

- **Property Preservation**: The system attempts to preserve block properties like rotation, facing direction, etc. when replacing blocks
- **Creative Mode**: Block replacement is disabled in creative mode - you'll always get the exact blocks from the structure
- **Inventory Check**: The tool will only use blocks you actually have in your inventory
- **Order Matters**: The tool will use the first available equivalent block it finds in your inventory
- **Config Reload**: Changes to the config require a game restart to take effect

## Troubleshooting Inventory Substitution

- **Invalid Block IDs**: If you specify an invalid block ID, it will be ignored and logged to the console
- **No Replacement Found**: If no equivalent blocks are available in your inventory, the build will fail with an "insufficient blocks" message
- **Property Mismatch**: If the replacement block doesn't support the same properties as the original, default values will be used
