package com.gmail.frogocomics.slabify.shape;

/**
 * Compatability shim for {@link com.jeffch.slabify.shape.Shape.Options}. The package was renamed from com.gmail.
 * frogocomics to com.jeffch.
 */
@Deprecated
public final class Shape {
  @Deprecated
  public enum Options {
    DISABLE, ENABLE, EIGHTHS, QUARTERS, HALVES
  }
}
