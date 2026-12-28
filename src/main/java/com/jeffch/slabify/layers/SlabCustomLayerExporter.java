/*
 *     A plugin for WorldPainter that adds additional shape detail to terrain.
 *     Copyright (C) 2026  Jeff Chen
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.jeffch.slabify.layers;

import com.jeffch.slabify.shape.Shape;
import com.jeffch.slabify.Constants;
import com.jeffch.slabify.linalg.Matrix;
import com.jeffch.slabify.shape.*;
import com.jeffch.slabify.shape.Shape.Options;
import com.jeffch.slabify.utils.Pair;
import com.jeffch.slabify.utils.Utils;
import org.jspecify.annotations.Nullable;
import org.pepsoft.minecraft.Chunk;
import org.pepsoft.minecraft.Material;
import org.pepsoft.worldpainter.Dimension;
import org.pepsoft.worldpainter.MixedMaterial;
import org.pepsoft.worldpainter.Platform;
import org.pepsoft.worldpainter.Tile;
import org.pepsoft.worldpainter.exporting.AbstractLayerExporter;
import org.pepsoft.worldpainter.exporting.FirstPassLayerExporter;
import org.pepsoft.worldpainter.exporting.SecondPassLayerExporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.Map.Entry;

import static com.jeffch.slabify.Constants.CHUNK_SIZE;
import static com.jeffch.slabify.Constants.CQ_NAMESPACE;
import static org.pepsoft.minecraft.Constants.MC_HALF;
import static org.pepsoft.minecraft.Constants.MC_WATER;
import static org.pepsoft.worldpainter.Constants.TILE_SIZE;

public final class SlabCustomLayerExporter extends AbstractLayerExporter<Slab> implements
    FirstPassLayerExporter {

  private static final Logger logger = LoggerFactory.getLogger(SlabCustomLayerExporter.class);
  // Rendering a column of chunks touches at most 6 tiles, so the 8 most recently used shapemaps cover those in use
  private static final int MAX_CACHED_SHAPEMAPS = 8;
  private final List<Matrix> shapeMatrices = new ArrayList<>();
  private final List<Matrix> shapeMatricesStacked = new ArrayList<>();
  private final Map<String, Set<Integer>> availableIndices = new HashMap<>();
  private final Set<Integer> layerIndices = new HashSet<>();
  private final Set<Integer> allIndices = new HashSet<>();
  private final Map<String, Set<Integer>> availableIndicesNoLayer = new HashMap<>();
  private final Map<String, Set<Integer>> availableIndicesStacked = new HashMap<>();
  private final Map<Tile, Shapemap> shapemaps = new LinkedHashMap<>(16, 0.75f, true) {
    @Override
    protected boolean removeEldestEntry(Entry<Tile, Shapemap> eldest) {
      return size() > MAX_CACHED_SHAPEMAPS;
    }
  };
  private final boolean stacking;
  // As block names are in the world, since the list is typed by hand
  private final Set<String> replaceSet = new HashSet<>();
  private int fullIdx;
  private int fullIdxStacked;
  private int emptyIdx;
  private Shape[] listShapes;
  private int[] listLocalIds;
  private int[] listHeights; // 0 if cut, 1+ if fill
  private Options[] listOptions; // Option corresponding to shape
  private Shape[] listShapesStacked;
  private int[] listLocalIdsStacked;
  private Options[] listOptionsStacked;
  private int resolution = 1;
  private Map<String, Material> mapping;
  // Buffers
  private float[][] heightmapBuffer;
  private float[][] differenceBuffer;

  private boolean disable = false;

  /**
   * Create a new exporter.
   *
   * @param dimension the dimension to export.
   * @param platform  the platform to export to.
   * @param layer     the layer to export.
   */
  public SlabCustomLayerExporter(Dimension dimension, Platform platform, Slab layer) {
    super(dimension, platform, null, layer);

    logger.debug("Creating {}", getClass().getName());

    stacking = layer.supportsStacking() && layer.allowConquest();

    for (String name : layer.getReplaceSet()) {
      replaceSet.add(Utils.withNamespace(name.toLowerCase(Locale.ROOT)));
    }

    if (layer.mimicsTerrain()) {
      mapping = layer.getMapping();

      if (mapping.isEmpty()) {
        logger.warn("The layer \"{}\" has an empty mapping.", layer.getName());
        disable = true;
      }
    }

    // Disable if all shapes are disabled
    if (layer.getShapes().values().stream().allMatch(options -> options == Options.DISABLE)) {
      disable = true;
    } else {
      // If there are shapes that are enabled, get a list of the shapes

      // Conquest shapes only have Conquest blocks, so they are left out if the layer does not allow those
      Map<Shape, Options> shapes = new LinkedHashMap<>();
      for (Entry<String, Options> entry : layer.getShapes().entrySet()) {
        Shape shape = Shapes.shapesList.get(Shapes.shapesMap.inverse().get(entry.getKey()));

        if (entry.getValue() != Options.DISABLE && (shape.isVanilla() || layer.allowConquest())) {
          shapes.put(shape, entry.getValue());
          resolution = Math.max(resolution, shape.getMinResolution(entry.getValue()));
        }
      }

      List<ShapeIndex> shapeIndices = new ArrayList<>();
      List<ShapeIndex> shapeIndicesStacked = new ArrayList<>();

      for (Entry<Shape, Options> entry : shapes.entrySet()) {
        Shape shape = entry.getKey();
        Optional<List<Matrix>> optBakedShapes = shape.getShapeMatrices(entry.getValue(), resolution);

        if (optBakedShapes.isPresent()) {
          List<Matrix> bakedShapes = optBakedShapes.get();

          // Fill + 1
          shapeMatrices.addAll(bakedShapes);

          for (int i = 0; i < bakedShapes.size(); i++) {
            shapeIndices.add(new ShapeIndex(shape, i, 1, entry.getValue()));
          }

          if (shape.supportsStacking()) {
            shapeMatricesStacked.addAll(bakedShapes);

            for (int i = 0; i < bakedShapes.size(); i++) {
              shapeIndicesStacked.add(new ShapeIndex(shape, i, 1, entry.getValue()));
            }
          }

          if (!stacking) {
            // Fill + 2
            for (Matrix m : bakedShapes) {
              Matrix copyM = m.clone();
              copyM.add(1);
              shapeMatrices.add(copyM);
            }

            for (int i = 0; i < bakedShapes.size(); i++) {
              shapeIndices.add(new ShapeIndex(shape, i, 2, entry.getValue()));
            }

            // Cut + 0
            for (Matrix m : bakedShapes) {
              Matrix copyM = m.clone();
              copyM.sub(1);
              shapeMatrices.add(copyM);
            }

            for (int i = 0; i < bakedShapes.size(); i++) {
              shapeIndices.add(new ShapeIndex(shape, i, 0, entry.getValue()));
            }
          }
        }
      }

      // Add additional shapes: full and empty
      shapeMatrices.addAll(FullShape.getInstance().getShapeMatrices(null, resolution).get());
      shapeIndices.add(new ShapeIndex(FullShape.getInstance(), 0, 1, null));
      shapeMatrices.addAll(EmptyShape.getInstance().getShapeMatrices(null, resolution).get());
      shapeIndices.add(new ShapeIndex(EmptyShape.getInstance(), 0, 1, null));

      shapeMatricesStacked.addAll(FullShape.getInstance().getShapeMatrices(null, resolution).get());
      shapeIndicesStacked.add(new ShapeIndex(FullShape.getInstance(), 0, 1, null));
      shapeMatricesStacked.addAll(EmptyShape.getInstance().getShapeMatrices(null, resolution).get());
      shapeIndicesStacked.add(new ShapeIndex(EmptyShape.getInstance(), 0, 1, null));

      fullIdx = shapeMatrices.size() - 2;
      fullIdxStacked = shapeMatricesStacked.size() - 2;
      emptyIdx = shapeMatrices.size() - 1;

      listShapes = new Shape[shapeMatrices.size()];
      listLocalIds = new int[shapeMatrices.size()];
      listHeights = new int[shapeMatrices.size()];
      listOptions = new Options[shapeMatrices.size()];
      listShapesStacked = new Shape[shapeMatricesStacked.size()];
      listLocalIdsStacked = new int[shapeMatricesStacked.size()];
      listOptionsStacked = new Options[shapeMatricesStacked.size()];

      for (int i = 0; i < shapeIndices.size(); i++) {
        ShapeIndex s = shapeIndices.get(i);
        listShapes[i] = s.shape();
        listLocalIds[i] = s.localId();
        listHeights[i] = s.height();
        listOptions[i] = s.option();
      }

      for (int i = 0; i < shapeIndicesStacked.size(); i++) {
        ShapeIndex s = shapeIndicesStacked.get(i);
        listShapesStacked[i] = s.shape();
        listLocalIdsStacked[i] = s.localId();
        listOptionsStacked[i] = s.option();
      }

      for (int i = 0; i < listShapes.length; i++) {
        allIndices.add(i);

        if (listShapes[i] instanceof LayerShape || listShapes[i] instanceof AltLayerShape) {
          layerIndices.add(i);
        }
      }

      // Create buffers
      heightmapBuffer = new float[TILE_SIZE * resolution][TILE_SIZE * resolution];
      differenceBuffer = new float[TILE_SIZE * resolution][TILE_SIZE * resolution];
    }
  }

  /**
   * Check whether a block is any kind of water, including flowing water; the same test as WorldPainter's
   * {@code PostProcessor.containsAnyWater}.
   */
  private static boolean isWater(Material material) {
    return material.containsWater() || material.isNamed(MC_WATER);
  }

  /**
   * Get the block to leave in place of a removed block: water if it held water, such as seagrass, so that no air pocket
   * is left underwater, otherwise air.
   *
   * @param removed the removed block.
   * @return the block to leave in its place.
   */
  private static Material emptied(Material removed) {
    return isWater(removed) ? Material.STATIONARY_WATER : Material.AIR;
  }

  /**
   * This method will be invoked once for every chunk as it is being created during an Export. It
   * should read the layer values for its own layer from the {@link Tile} and then edit the
   * {@link Chunk} as required. For {@code Tile}s that don't contain this layer this method will not
   * be executed at all.
   *
   * <p>For most layers you will only need to implement this <em>or</em>
   * {@link SecondPassLayerExporter}, not both, although that is possible for complicated
   * situation.
   *
   * <p>Note that the operation must be deterministic. I.e. it must produce the same results for
   * the same world seed and coordinates, and the results must align with those that the exporter
   * would create for the same world seed in neighbouring chunks.
   *
   * @param tile  The {@code Tile} that the current chunk belongs to. Get the layer values from this
   *              object.
   * @param chunk The {@code Chunk} that is currently being created. Apply your changes to this
   *              object.
   */
  public void render(Tile tile, Chunk chunk) {

    if (!disable) {
      int xOffset = (chunk.getxPos() & 7) << 4;
      int zOffset = (chunk.getzPos() & 7) << 4;
      MixedMaterial mixedMaterial = layer.getMaterial();
      long seed = dimension.getSeed();

      Shapemap shapemap;

      // Create shape map and difference map
      if (shapemaps.containsKey(tile)) {
        // The tile was already created
        shapemap = shapemaps.get(tile);
      } else {
        logger.debug("Upscaling tile: {}, {}", tile.getX(), tile.getY());

        if (resolution == 1) {
          // No upscaling, just copy over everything.
          for (int x = 0; x < TILE_SIZE; x++) {
            for (int y = 0; y < TILE_SIZE; y++) {
              heightmapBuffer[x][y] = tile.getHeight(x, y);
            }
          }
        } else {
          Utils.upscaleTile(tile, dimension, layer.getInterpolation(), resolution, heightmapBuffer);
        }

        Utils.getDifference(heightmapBuffer, tile, layer.getHeight(), differenceBuffer);

        if (stacking) {
          boolean[][] layerValue = new boolean[TILE_SIZE][TILE_SIZE];

          for (int x = 0; x < TILE_SIZE; x++) {
            for (int y = 0; y < TILE_SIZE; y++) {
              layerValue[x][y] = tile.getBitLayerValue(layer, x, y);
            }
          }

          // Determine the maximum vertical delta, and if high, switch to an alterative strategy
          Pair<Float, Float> maxMin = Utils.findMinAndMax(differenceBuffer, layerValue, resolution);
          float heightDelta = maxMin.first() - maxMin.second();
          if (heightDelta < 5) { // Arbitrary
            shapemap = Shapes.findMostSimilarShapes(differenceBuffer, resolution, shapeMatrices, shapeMatricesStacked, true, layerValue);
          } else { // Steep slopes present and faster to use optimization
            shapemap = Shapes.findMostSimilarShapesRagged(differenceBuffer, resolution, shapeMatrices, shapeMatricesStacked, layerValue);
          }
        } else {
          shapemap = Shapes.findMostSimilarShapes(differenceBuffer, resolution, shapeMatrices, shapeMatricesStacked, false, null);
        }
        shapemaps.put(tile, shapemap);
      }

      for (int x = 0; x < CHUNK_SIZE; x++) {
        int localX = xOffset + x;
        int worldX = (chunk.getxPos() << 4) + x;

        for (int z = 0; z < CHUNK_SIZE; z++) {
          int localZ = zOffset + z;
          int worldZ = (chunk.getzPos() << 4) + z;

          // Do not place anything if the layer is not present
          if (!tile.getBitLayerValue(layer, localX, localZ)) {
            continue;
          }

          // Note: z is vertical direction in this case.
          int terrainHeight = tile.getIntHeight(localX, localZ);
          Material blockBelow = chunk.getMaterial(x, terrainHeight, z);

          // Do not place anything if the block below is not solid, such as on the Void layer
          if (!blockBelow.solid) {
            continue;
          }

          // Block stacking
          if (stacking) {
            // Do not place anything if there is no slab material specified for the underlying block
            if (layer.mimicsTerrain() && !mapping.containsKey(blockBelow.name)) {
              continue;
            }

            Material baseMaterial = layer.mimicsTerrain() ? mapping.get(blockBelow.name)
                : mixedMaterial.getMaterial(seed, worldX, worldZ, terrainHeight + 1);

            if (!Shapes.isAvailable(baseMaterial.name)) {
              continue;
            }

            if (!availableIndices.containsKey(baseMaterial.name)) {
              availableIndices.put(baseMaterial.name, getAvailableIndices(baseMaterial.name, false));
            }

            Set<Integer> availableIndex = availableIndices.get(baseMaterial.name);

            if (!availableIndicesNoLayer.containsKey(baseMaterial.name)) {
              Set<Integer> s = new HashSet<>(availableIndex);
              s.removeAll(layerIndices);
              availableIndicesNoLayer.put(baseMaterial.name, s);
            }

            if (!availableIndicesStacked.containsKey(baseMaterial.name)) {
              availableIndicesStacked.put(baseMaterial.name, getAvailableIndices(baseMaterial.name, true));
            }

            Set<Integer> availableIndexNoLayer = availableIndicesNoLayer.get(baseMaterial.name);
            Set<Integer> availableIndexStacked = availableIndicesStacked.get(baseMaterial.name);

            boolean topFound = false;
            int localRange = shapemap.getRange(localX, localZ);
            int localMinZ = shapemap.getMinZ(localX, localZ);

            for (int relZ = localRange - 1; relZ >= 0; relZ--) {
              // Switch lists where the shapemap does: below the first level whose closest shape is not empty
              boolean top = !topFound;
              if (top && shapemap.getIndexAt(localX, localZ, relZ, allIndices) != emptyIdx) {
                topFound = true;
              }

              int idx = shapemap.getIndexAt(localX, localZ, relZ, top ? availableIndex : availableIndexStacked);

              if (top && layerIndices.contains(idx) && relZ >= 1) {
                // Index indicates a layer shape; ensure that layer shapes only end up on full blocks
                int belowIdx = shapemap.getIndexAt(localX, localZ, relZ - 1, availableIndexStacked);

                // Block below layer is NOT full block
                if (belowIdx != fullIdxStacked) {
                  idx = shapemap.getIndexAt(localX, localZ, relZ, availableIndexNoLayer);
                }
              }

              Material slabMaterial = top ? listShapes[idx].getMaterial(baseMaterial, listLocalIds[idx], listOptions[idx]) :
                  listShapesStacked[idx].getMaterial(baseMaterial, listLocalIdsStacked[idx], listOptionsStacked[idx]);

              // If material is empty, skip
              if (slabMaterial == Material.AIR) {
                continue;
              }

              if (idx == (top ? fullIdx : fullIdxStacked) && relZ + localMinZ + 1 <= 0) {
                continue;
              }

              int h1 = terrainHeight + relZ + localMinZ + 2;
              Material blockAbove = (h1 < maxHeight) && (h1 >= minHeight) ? chunk.getMaterial(x, h1, z) : Material.AIR;

              // Check for waterlogging; full blocks cannot be waterlogged
              Shape shape = top ? listShapes[idx] : listShapesStacked[idx];
              int waterLevel = tile.getWaterLevel(localX, localZ);
              if (!(shape instanceof FullShape) && (isWater(blockAbove)
                  || (terrainHeight < waterLevel && terrainHeight + relZ + localMinZ < waterLevel))) {
                slabMaterial = Utils.waterlog(slabMaterial);
              }

              int h = terrainHeight + relZ + localMinZ + 1;
              if (h >= maxHeight || h < minHeight) {
                continue;
              }

              // Above the terrain, only full blocks replace everything, as without stacking; below it, shapes cut in
              if (h > terrainHeight && !(shape instanceof FullShape) && !canReplace(chunk.getMaterial(x, h, z))) {
                continue;
              }

              shape.place(worldX, h, worldZ, x, z, chunk, slabMaterial, baseMaterial);
            }
          } else { // No block stacking
            // Get blocks
            String materialStr = blockBelow.name;
            Material blockAbove =
                (terrainHeight < maxHeight - 1) ? chunk.getMaterial(x, terrainHeight + 1, z) : null;

            // Do not place anything if there is no slab material specified for the underlying block
            if (layer.mimicsTerrain() && !mapping.containsKey(materialStr)) {
              continue;
            }

            Material blockTwoAbove =
                (terrainHeight < maxHeight - 2) ? chunk.getMaterial(x, terrainHeight + 2, z)
                    : null;

            Material baseMaterial = layer.mimicsTerrain() ? mapping.get(materialStr)
                : mixedMaterial.getMaterial(seed, worldX, worldZ, terrainHeight + 1);

            if (!Shapes.isAvailable(baseMaterial.name)) {
              continue;
            }


            if (!availableIndices.containsKey(baseMaterial.name)) {
              availableIndices.put(baseMaterial.name, getAvailableIndices(baseMaterial.name, false));
            }

            int idx = shapemap.getIndexAt(localX, localZ, -1, availableIndices.get(baseMaterial.name));
            Material slabMaterial = listShapes[idx].getMaterial(baseMaterial, listLocalIds[idx], listOptions[idx]);

            // If material is empty, skip
            if (slabMaterial == Material.AIR) {
              continue;
            }

            // If material is Conquest and the layer does not allow Conquest, skip
            if (slabMaterial.namespace.equals(CQ_NAMESPACE) && !layer.allowConquest()) {
              continue;
            }

            int height = listHeights[idx];

            if (height >= 1 && blockAbove == null) {
              continue;
            }

            if (height == 1) {
              // Full blocks will replace everything no matter what
              if (!(listShapes[idx] instanceof FullShape) && !canReplace(blockAbove)) {
                continue;
              }

              // Check for waterlogging; full blocks cannot be waterlogged
              if (!(listShapes[idx] instanceof FullShape) && (isWater(blockAbove)
                  || terrainHeight + 1 < tile.getWaterLevel(localX, localZ))) {
                slabMaterial = Utils.waterlog(slabMaterial);
              }

              // Place the block
              listShapes[idx].place(worldX, terrainHeight + 1, worldZ, x, z, chunk, slabMaterial, baseMaterial);

              if (Constants.CORRECT) {
                if (listShapes[idx] instanceof FullShape) {
                  // Plants can stand on a full block, but not the upper half of a tall plant whose lower half it replaced
                  if (isDoubleBlock(blockAbove, blockTwoAbove)) {
                    chunk.setMaterial(x, terrainHeight + 2, z, emptied(blockTwoAbove));
                  }
                } else {
                  removeUnsupported(chunk, x, terrainHeight + 1, z);
                }
              }
            } else if (height == 2) {
              // The base only replaces what the shape could, or it could leave the top of a tall plant floating
              if (!canReplace(blockAbove)) {
                continue;
              }

              // Set the base material
              chunk.setMaterial(x, terrainHeight + 1, z, baseMaterial);

              if (blockTwoAbove == null) {
                continue;
              }

              // Full blocks will replace everything no matter what
              if (!(listShapes[idx] instanceof FullShape) && !canReplace(blockTwoAbove)) {
                continue;
              }

              // Check for waterlogging (the full shape is only ever registered at height 1)
              if (isWater(blockTwoAbove) || terrainHeight + 2 < tile.getWaterLevel(localX, localZ)) {
                slabMaterial = Utils.waterlog(slabMaterial);
              }

              // Place the block
              listShapes[idx].place(worldX, terrainHeight + 2, worldZ, x, z, chunk, slabMaterial, baseMaterial);

              if (Constants.CORRECT) {
                removeUnsupported(chunk, x, terrainHeight + 2, z);
              }
            } else { // Cut, height == 0
              // Check for waterlogging
              if (isWater(blockBelow) || (blockAbove != null && isWater(blockAbove))
                  || terrainHeight < tile.getWaterLevel(localX, localZ)) {
                slabMaterial = Utils.waterlog(slabMaterial);
              }

              // Place the block
              listShapes[idx].place(worldX, terrainHeight, worldZ, x, z, chunk, slabMaterial, baseMaterial);

              // Plants that stood on the terrain block now stand on the shape
              if (Constants.CORRECT) {
                removeUnsupported(chunk, x, terrainHeight, z);
              }
            }
          }
        }
      }
    }
  }

  private Set<Integer> getAvailableIndices(String baseMaterial, boolean stacked) {
    List<String> availableShapes = Shapes.getAvailableShapes(baseMaterial);
    Set<Integer> availableIndices = new HashSet<>();

    if (Shapes.isAvailable(baseMaterial)) {
      Shape[] arr = stacked ? listShapesStacked : listShapes;

      for (int i = 0; i < arr.length; i++) {

        Shape shape = arr[i];
        if (availableShapes.contains(shape.getName())) {
          if (layer.allowConquest() || (Shapes.getMaterial(shape, baseMaterial) != null &&
              !Shapes.getMaterial(shape, baseMaterial).startsWith(CQ_NAMESPACE))) {
            availableIndices.add(i);
          } else if (shape instanceof FullShape || shape instanceof EmptyShape) {
            availableIndices.add(i);
          }
        }
      }
    }

    return availableIndices;
  }

  /**
   * Check whether a shape other than a full block may replace a block that is already there. If the layer replaces
   * non-solid blocks, any non-solid block may be replaced; otherwise only air and water.
   *
   * @param existing the block that is already there.
   * @return {@code true} if the shape may replace the block.
   */
  private boolean canReplace(Material existing) {
    switch (layer.getReplacementMethod()) {
      case AIR:
        return existing == Material.AIR || isWater(existing);
      case CUSTOM:
        return existing == Material.AIR || isWater(existing) || replaceSet.contains(existing.name);
      case VANILLA:
        return !existing.solid;
      case EVERYTHING:
        return true;
      default: // This should be reached
        throw new IllegalArgumentException("The layer's replacement method cannot be null");
    }
  }

  /**
   * Check whether two blocks form a double-height block such as tall grass.
   *
   * @param lower the lower block.
   * @param upper the upper block.
   * @return {@code true} if the two blocks for a double-height block.
   */
  private boolean isDoubleBlock(@Nullable Material lower, @Nullable Material upper) {
    return lower != null && upper != null && lower.hasProperty(MC_HALF) && lower.getProperty(MC_HALF).equals("lower") &&
        upper.hasProperty(MC_HALF) && upper.getProperty(MC_HALF).equals("upper") && lower.name.equals(upper.name);
  }

  /**
   * Remove the blocks standing on a block that was replaced by a shape they cannot stand on, such as plants, both halves
   * of tall plants, stacks of sugar cane and snow. These are the blocks that WorldPainter considers insubstantial; blocks
   * it does not know, such as Conquest blocks, are left alone. WorldPainter's own removal of unsupported plants cannot be
   * relied on, as it can be turned off.
   *
   * @param chunk the chunk.
   * @param x     the chunk X coordinate.
   * @param y     the height of the replaced block.
   * @param z     the chunk Z coordinate.
   */
  private void removeUnsupported(Chunk chunk, int x, int y, int z) {
    for (int h = y + 1; h < maxHeight; h++) {
      Material material = chunk.getMaterial(x, h, z);

      // Air and water are not insubstantial, so this stops at the top of whatever rested on the block
      if (!material.insubstantial) {
        break;
      }

      chunk.setMaterial(x, h, z, emptied(material));
    }
  }

  private record ShapeIndex(Shape shape, int localId, int height, @Nullable Options option) {
  }
}
