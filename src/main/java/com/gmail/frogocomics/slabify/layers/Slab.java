package com.gmail.frogocomics.slabify.layers;

import com.gmail.frogocomics.slabify.shape.Shape;
import com.jeffch.slabify.shape.Shapes;
import org.pepsoft.minecraft.Material;
import org.pepsoft.worldpainter.MixedMaterial;
import org.pepsoft.worldpainter.layers.CustomLayer;

import java.awt.*;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamException;
import java.io.Serial;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Compatability shim for {@link com.jeffch.slabify.layers.Slab}. The package was renamed from com.gmail.frogocomics
 * to com.jeffch.
 */
@Deprecated
@SuppressWarnings("unused")
public final class Slab extends CustomLayer {
  @Serial
  private static final long serialVersionUID = 2L;
  private MixedMaterial material;
  private boolean replace;
  private boolean mimic;
  private float height;
  private boolean conquest;
  private Map<String, Material> mapping;
  private Map<String, Shape.Options> shapes;
  private Interpolation interpolation;
  private boolean stacking;

  private Slab() {
    super("", "", DataSize.BIT, 0, Color.BLACK);
  }

  @Serial
  private void readObject(ObjectInputStream stream) throws IOException, ClassNotFoundException {
    stream.defaultReadObject();

    // Remove shapes that are not in the shapes list
    shapes.keySet().retainAll(Shapes.shapesMap.values());
  }

  @Serial
  private Object readResolve() throws ObjectStreamException {
    com.jeffch.slabify.layers.Slab real = new com.jeffch.slabify.layers.Slab(getName(), material);
    real.setPaint(getPaint());
    real.setOpacity(getOpacity());
    real.setBiome(getBiome());
    real.setHide(isHide());
    real.setExport(isExport());
    real.setExportIndex(getExportIndex());
    real.setPalette(getPalette());
    real.setPaletteIndex(getPaletteIndex());
    real.setReplacementMethod(replace ? com.jeffch.slabify.layers.Slab.Replacement.VANILLA
        : com.jeffch.slabify.layers.Slab.Replacement.AIR);
    real.setMimic(mimic);
    real.setHeight(height);
    real.setAllowConquest(conquest);
    real.setMapping(mapping);

    // Shapes
    Map<String, com.jeffch.slabify.shape.Shape.Options> convertedShapes = new LinkedHashMap<>();
    if (shapes != null) {
      for (Map.Entry<String, com.gmail.frogocomics.slabify.shape.Shape.Options> entry : shapes.entrySet()) {
        convertedShapes.put(entry.getKey(), com.jeffch.slabify.shape.Shape.Options.valueOf(entry.getValue().name()));
      }
    }
    real.setShapes(convertedShapes);

    real.setInterpolation(com.jeffch.slabify.layers.Slab.Interpolation.valueOf(interpolation.name()));
    real.setStacking(stacking);

    // For shapes that do not exist in the shapes list add default option
    for (com.jeffch.slabify.shape.Shape shape : Shapes.shapesList) {
      String shapeName = shape.getName();

      if (!shapes.containsKey(shapeName) && shape.getDefaultOption() != null) {
        real.getShapes().put(shapeName, shape.getDefaultOption());
      }
    }

    return real;
  }

  @Deprecated
  public enum Interpolation {
    BILINEAR, BICUBIC
  }
}
