package io.vproxy.vfx.control.drag;

import javafx.scene.input.MouseEvent;

/** Measures drag displacement from the scene origin, including positions outside the scene. */
public abstract class SceneDragHandler extends DragHandler {
    @Override
    protected double[] getOffset(MouseEvent event) {
        return new double[]{event.getSceneX(), event.getSceneY()};
    }
}
