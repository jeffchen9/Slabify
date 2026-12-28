<h1>
  <img src="images/logo.png" alt="Logo" width="48" style="vertical-align: middle;">
  Slabify
</h1>

This is a _WorldPainter_ plugin designed to add slab and stair detail to terrain and increase
the effective resolution of the terrain. **Current version: 1.2.2**


<h2>
  <img src="images/logo.png" alt="Logo" width="24" style="vertical-align: middle;">
  Possibilities
</h2>


Currently, the following is supported:

* Automatic stair and slab placement on terrain
* Support for _Conquest Reforged_ shapes such as vertical slabs
* Bicubic and bilinear interpolation to upscale the internal heightmap

<h2>
  <img src="images/logo.png" alt="Logo" width="24" style="vertical-align: middle;">
  Samples
</h2>

![Vanilla comparison](images/vanillacomparison.jpg)

![Conquest comparison](images/conquestcomparison.jpg)
<h2>
<img src="images/logo.png" alt="Logo" width="24" style="vertical-align: middle;">
Installation and usage
</h2>

Place the `SlabifyPlugin-X.X.X.jar` into the _WorldPainter_ `plugins` folder. On Windows, this would be
`%AppData%/WorldPainter/plugins`. Alternatively, you can click on "Open plugins folder" in the _WorldPainter_
toolbar.

![How to open plugin folder](images/plugins_folder.png)

Creating a slab layer is done in a similar manner to a custom object layer.

![How to create a slab layer](images/create_layer.png)

![Slabify GUI](images/gui1.png)

| Number | Name                    | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
|--------|-------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1      | Name                    | The name of the layer. Each layer needs a different name.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| 2      | Paint                   | The color and opacity of the layer.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| 3      | Material                | The material of the slab. This is not used if **Option 5** is selected. The blocks must be full blocks. For example, `minecraft:stone` is correct, but nothing will be placed for `minecraft:stone_slab`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| 4      | Replace                 | Which existing blocks slabs and other shapes may replace: **Only air** (and water), **Nonsolid blocks** (such as grass), **Custom block list** (click "Set custom blocks" to enter their full names, such as `minecraft:stone`), or **All blocks**.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| 5      | Mimic underlying blocks | Select this option to enable **Options 10 to 15**.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| 6      | Height increase         | The amount to increase the height by. Allowable values range from 0 to 1.5. Setting this value to 0 will result in both the removal and addition of blocks to the terrain. Setting this value to 0.5 will result in (typically) only the addition of blocks to the terrain. For reference, the _WorldPainter_ frost layer increases the terrain height by 0.5.                                                                                                                                                                                                                                                                                                                                                                        |
| 7      | Use Conquest blocks     | Select this option to allow blocks from the `conquest` namespace. If it is not selected, Conquest shapes are not placed.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 8      | Allowed shapes          | Click "Edit" to open a dialog to select the shapes to use (e.g., stairs and slabs). The number of enabled shapes and the export resolution are shown next to the button.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 9      | Interpolation method    | The interpolation method to use to inform slab and shape placement. Bilinear is faster and bicubic is slower. However, bicubic interpolation results in sharper images and may result in better-looking terrain in certain applications.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 10     | "Mimic" table           | This table will only be active if **Option 5** is selected. This allows the placement of a certain slab material on top of a terrain material. For instance, if the underlying block is `minecraft:stone` and the slab block is `minecraft:diorite`, diorite slabs and stairs will be placed on top of stone blocks wherever needed. Like **Option 3**, the slab block _must_ be a full block. `minecraft:diorite` is correct, but `minecraft:diorite_slab` is not! Entering an underlying block fills in the same block as the slab, if it has any shapes. A slab block without any shapes is shown in red. Drag the dots on the left to reorder rows, and right-click a row for more operations, such as inserting and duplicating. |
| 11     | Add table entry         | Add an extra row to the end of the table.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| 12     | Remove table entries    | Remove the selected rows of the table. Right-click this button to remove all rows.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| 13     | Load configuration      | Load a previous table configuration from a CSV file. This replaces the current table.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| 14     | Save configuration      | Save the current table configuration to a CSV file.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| 15     | Visualizer              | Visualize how the slabs/stairs would look on the underlying block.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| 16     | Preview                 | Shows how the layer looks on sample terrain with the current settings. Drag the line to the left of the preview to resize it.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| 17     | Preview pattern         | The pattern in which the layer is painted on the sample terrain.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |

![Allowed shapes dialog](images/gui2.png)

Slabs and stairs are enabled by default. Shapes in bold with an asterisk need **Option 7** to be selected. Not every
block has every shape, and no issues will arise if a shape that is not available is selected. Note that in Vanilla
Minecraft, the "Layer" shape is only available for `minecraft:snow_block` (as snow layers). The "Head" shape places
player heads with a matching texture.

Some shapes come in several sizes: **Eighths**, **Quarters** and **Halves**. Finer sizes give more detail, but raise the
export resolution, which makes the export slower.

* **Enable all, up to**: Enables every shape except "Head", each at its finest size up to the one you click.
* **Reset to defaults**: Selects the shapes that a new layer starts with.
* **Enable Conquest shape stacking**: Normally, only one shape is placed at each block position on the map. On steep
  terrain, where the surface rises by several blocks within one position, a single shape cannot follow the whole slope.
  With stacking, several shapes can be placed on top of each other there, such as a vertical slab with a vertical quarter
  above it. This is slower and needs **Option 7** to be selected.
* **Export resolution**: How finely each block is divided to choose shapes. For example, 2× divides it into 2 by 2 parts.

**Advanced**: After running the plugin at least once, there should be a file
`%AppData%/WorldPainter/mappings.csv`.
This file links together blocks and their slab and stair (and Conquest shape) variants. The first column represents
the block to be entered and the remaining columns represent the variants connected to that block. If you
are unsure which block to enter to get a certain slab material, this file is your guide. While you can also
add your own rows to this file, it is comprehensive for both Vanilla Minecraft and Conquest Reforged.

Slabify has the same list built in, and a row in your file replaces the built-in row for that block. Updates to Slabify
do not change your file, but new blocks still work without being in it. To get corrected rows as well, delete the file,
and a new one will be created the next time the plugin runs. This also removes any rows you added.

<h2>
  <img src="images/logo.png" alt="Logo" width="24" style="vertical-align: middle;">
  Note
</h2>

**This plugin is still under development.** If a bug occurs, please contact me through Discord or create an issue.
Files with layers created by older versions will be backwards compatible with newer versions unless noted
otherwise. As my time is limited, contributions are highly welcome!

<h2>
  <img src="images/logo.png" alt="Logo" width="24" style="vertical-align: middle;">
  Distributing
</h2>

Slabify is _open source_ software, licensed under the GPL version 3. This means that if you distribute it, original or
in modified form, you must also distribute it (including your changes) as open source under the GPL version 3 (or
later). See the [LICENCE](LICENCE) file for details.