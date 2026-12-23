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
import com.jeffch.slabify.shape.Shape.Options;
import com.jeffch.slabify.shape.Shapes;
import org.pepsoft.minecraft.Material;
import org.pepsoft.worldpainter.Dimension;
import org.pepsoft.worldpainter.MixedMaterial;
import org.pepsoft.worldpainter.MixedMaterialManager;
import org.pepsoft.worldpainter.Platform;
import org.pepsoft.worldpainter.exporting.LayerExporter;
import org.pepsoft.worldpainter.layers.CustomLayer;
import org.pepsoft.worldpainter.layers.exporters.ExporterSettings;
import org.pepsoft.worldpainter.layers.renderers.LayerRenderer;

import java.awt.*;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.util.*;

/**
 * Automatically place slabs according to the heightmap. The user can specify a specific slab to
 * use or use the "mimic" function, which looks at the underlying block to determine which slab
 * to apply.
 */
public final class Slab extends CustomLayer {

  /**
   * This class is serialized in the .world file when it is saved, so it must be stable.
   * <ul>
   *   <li>1 for {@code 1.0.0-SNAPSHOT-6} and before</li>
   *   <li>2 for {@code 1.0.0-SNAPSHOT-7} and after</li>
   * </ul>
   */
  @Serial
  private static final long serialVersionUID = 2L;
  private MixedMaterial material;
  @Deprecated
  @SuppressWarnings("unused")
  private boolean replace = false; // Deprecated as of version 1.2.0, replaced by "replaceMode"
  private Replacement replaceMode = Replacement.AIR;
  private Set<String> replaceSet = new HashSet<>();
  private boolean mimic = false;
  private float height = 0;
  private boolean conquest = false;
  private Map<String, Material> mapping = new LinkedHashMap<>();
  private Map<String, Options> shapes;
  private Interpolation interpolation = Interpolation.BILINEAR;
  private boolean stacking = false;

  /**
   * Create a new slab layer.
   *
   * @param name     the name of the layer.
   * @param material the material to use when the layer does not mimic the terrain.
   */
  public Slab(String name, MixedMaterial material) {
    // Load slab icon from resources
    super(name, "A layer of " + material.getName() + " slab on top of the terrain", DataSize.BIT,
        30, Color.RED);

    // Make sure the material is registered, in case it's new
    MixedMaterialManager.getInstance().register(material);
    this.material = material;

    // Create default properties
    Map<String, Options> shapes = new HashMap<>();

    for (Shape shape : Shapes.shapesList) {
      if (shape.getDefaultOption() != null) {
        shapes.put(shape.getName(), shape.getDefaultOption());
      }
    }

    this.shapes = shapes;
  }

  @Serial
  private void readObject(ObjectInputStream stream) throws IOException, ClassNotFoundException {
    stream.defaultReadObject();

    // Remove shapes that are not in the shapes list
    shapes.keySet().retainAll(Shapes.shapesMap.values());

    // For shapes that do not exist in the shapes list add default option
    for (Shape shape : Shapes.shapesList) {
      String shapeName = shape.getName();

      if (!shapes.containsKey(shapeName) && shape.getDefaultOption() != null) {
        shapes.put(shapeName, shape.getDefaultOption());
      }
    }

    // Set to default
    if (replaceMode == null) {
      replaceMode = Replacement.AIR;
    }
    if (replaceSet == null) {
      replaceSet = new HashSet<>();
    }
  }

  @Override
  public LayerRenderer getRenderer() {
    // If the paint happens to be an image, we just use the average color of the image instead.
    if (!(getPaint() instanceof Color)) {
      throw new IllegalStateException("Images are not supported");
    }

    return new SlabCustomLayerRenderer(((Color) getPaint()).getRGB(), getOpacity());
  }

  @Override
  public void setName(String name) {
    super.setName(name);
    setDescription("A layer of slab on top of the terrain");
  }

  @Override
  public String getType() {
    return "Slab";
  }

  /**
   * Get the material.
   *
   * @return the slab material.
   */
  public MixedMaterial getMaterial() {
    return material;
  }

  /**
   * Set the material.
   *
   * @param material the slab material.
   */
  public void setMaterial(MixedMaterial material) {
    this.material = material;
  }

  @Override
  public Class<? extends LayerExporter> getExporterType() {
    return SlabCustomLayerExporter.class;
  }

  @Override
  public LayerExporter getExporter(Dimension dimension, Platform platform,
                                   ExporterSettings settings) {
    return new SlabCustomLayerExporter(dimension, platform, this);
  }

  @Override
  public Slab clone() {
    Slab clone = (Slab) super.clone();
    clone.setMaterial(material.clone());
    clone.setReplacementMethod(replaceMode);
    clone.setReplaceSet(new HashSet<>(replaceSet));
    clone.setMimic(mimic);
    clone.setHeight(height);
    clone.setAllowConquest(conquest);
    clone.setMapping(mapping);
    clone.setShapes(shapes);
    clone.setStacking(stacking);
    clone.setInterpolation(interpolation);
    MixedMaterialManager.getInstance().register(clone.material);

    return clone;
  }

  /**
   * Get the replacement method.
   *
   * @return the replacement method.
   */
  public Replacement getReplacementMethod() {
    return replaceMode;
  }

  /**
   * Set the replacement mode.
   *
   * @param replaceMode the replacement mode.
   */
  public void setReplacementMethod(Replacement replaceMode) {
    this.replaceMode = replaceMode;
  }

  /**
   * Get the set of blocks to replace, when the replacement mode is {@link Replacement#CUSTOM}.
   *
   * @return the set of blocks to replace.
   */
  public Set<String> getReplaceSet() {
    return replaceSet;
  }

  /**
   * Set the set of blocks to replace, when the replacement mode is {@link Replacement#CUSTOM}.
   *
   * @param replaceSet the set of blocks to replace.
   */
  public void setReplaceSet(Set<String> replaceSet) {
    this.replaceSet = replaceSet;
  }

  /**
   * Get whether the layer will use the underlying block to determine the type of slab that will
   * be placed, if any.
   *
   * @return {@code true} if the layer will look at the underlying block.
   */
  public boolean mimicsTerrain() {
    return mimic;
  }

  /**
   * Set whether the layer will use the underlying block to determine the type of slab that will be
   * placed, if any.
   *
   * @param mimic if the layer will look at the underlying block.
   */
  public void setMimic(boolean mimic) {
    this.mimic = mimic;
  }

  /**
   * Get the height to add to the terrain.
   *
   * @return the height to add.
   */
  public float getHeight() {
    return height;
  }

  /**
   * Set the height to add to the terrain.
   *
   * @param height the height to add.
   */
  public void setHeight(float height) {
    // Check bounds--otherwise, strange behavior occurs
    if (height < 0 || height > 1.5) {
      throw new IllegalArgumentException("Height must be between 0 and 1.5");
    }

    this.height = height;
  }

  /**
   * Get whether the layer allows blocks with the {@code conquest} namespace.
   *
   * @return {@code true} if the layer allows Conquest blocks.
   */
  public boolean allowConquest() {
    return conquest;
  }

  /**
   * Set whether the layer allows blocks with the {@code conquest} namespace.
   *
   * @param conquest whether the layer allows Conquest blocks.
   */
  public void setAllowConquest(boolean conquest) {
    this.conquest = conquest;
  }

  /**
   * Get the mapping as an unmodifiable map.
   *
   * @return the mapping, where the key represents the underlying block as a {@link String} and the
   * slab block as a {@link Material}.
   */
  public Map<String, Material> getMapping() {
    return Collections.unmodifiableMap(mapping);
  }

  /**
   * Set the mapping.
   *
   * @param mapping the mapping. A {@link LinkedHashMap} is recommended.
   */
  public void setMapping(Map<String, Material> mapping) {
    this.mapping = mapping;
  }

  /**
   * Get a map of the option for each {@link Shape}.
   *
   * @return a map of the options.
   */
  public Map<String, Options> getShapes() {
    return shapes;
  }

  /**
   * Set a map of the options for each {@link Shape}.
   *
   * @param shapes a map of the options.
   */
  public void setShapes(Map<String, Options> shapes) {
    this.shapes = shapes;
  }

  /**
   * Get the interpolation method used for upscaling.
   *
   * @return the interpolation method.
   */
  public Interpolation getInterpolation() {
    return interpolation;
  }

  /**
   * Set the interpolation method used for upscaling.
   *
   * @param interpolation the interpolation method.
   */
  public void setInterpolation(Interpolation interpolation) {
    this.interpolation = interpolation;
  }

  /**
   * Set whether the layer supports shape stacking.
   *
   * @param stacking {@code true} if the layer allows shape stacking.
   */
  public void setStacking(boolean stacking) {
    this.stacking = stacking;
  }

  /**
   * Get whether the layer supports shape stacking.
   *
   * @return {@code true} if the layer allows shape stacking.
   */
  public boolean supportsStacking() {
    return stacking;
  }

  /**
   * Represents the interpolation method to use for stairs (or more complicated shapes).
   */
  public enum Interpolation {
    /**
     * Bilinear interpolation (faster)
     */
    BILINEAR("Bilinear"),
    /**
     * Bicubic interpolation (slower and sharper)
     */
    BICUBIC("Bicubic");

    private final String name;

    Interpolation(String name) {
      this.name = name;
    }

    @Override
    public String toString() {
      return name;
    }
  }

  /**
   * Options for dealing with existing blocks.
   */
  public enum Replacement {
    /**
     * Only replace air.
     */
    AIR("Only air"),
    /**
     * Only replace nonsolid vanilla blocks.
     */
    VANILLA("Nonsolid blocks"),
    /**
     * Only replace list of custom blocks.
     */
    CUSTOM("Custom block list"),
    /**
     * Replace everything.
     */
    EVERYTHING("All blocks");

    private final String displayName;

    Replacement(String displayName) {
      this.displayName = displayName;
    }

    @Override
    public String toString() {
      return displayName;
    }
  }
}