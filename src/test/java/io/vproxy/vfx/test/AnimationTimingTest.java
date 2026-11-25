package io.vproxy.vfx.test;

import io.vproxy.vfx.animation.AnimationGraph;
import io.vproxy.vfx.animation.AnimationGraphBuilder;
import io.vproxy.vfx.animation.AnimationNode;
import io.vproxy.vfx.util.algebradata.DoubleData;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

public class AnimationTimingTest extends Application {
    private double value;

    // Drive the real timer on the FX thread using reproducible pulse timestamps.
    private static AnimationTimer timer(AnimationGraph<?> graph) throws ReflectiveOperationException {
        var field = AnimationGraph.class.getDeclaredField("timer");
        field.setAccessible(true);
        return (AnimationTimer) field.get(graph);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @Override
    public void start(Stage stage) throws Exception {
        var a = new AnimationNode<>("A", new DoubleData(0));
        var b = new AnimationNode<>("B", new DoubleData(50));
        var c = new AnimationNode<>("C", new DoubleData(300));
        var transitions = new ArrayList<String>();
        var graph = new AnimationGraphBuilder<DoubleData>()
            .addNode(a).addNode(b).addNode(c)
            .addTwoWayEdge(a, b, 50).addTwoWayEdge(b, c, 250)
            .setStateTransferBeginCallback((from, to) -> transitions.add(from.name + to.name))
            .setApply((from, to, data) -> value = data.value)
            .build(a);
        long millisecond = 1_000_000L;
        long start = 1_000 * millisecond;
        graph.play(c);
        var timer = timer(graph);
        timer.handle(start);
        check(transitions.equals(List.of("AB")) && value == 0, "First pulse must start the edge");
        timer.handle(start + 24 * millisecond);
        check(value == 24, "First edge must advance from the first pulse");
        timer.handle(start + 68 * millisecond);
        check(graph.getCurrentNode() == b && value == 50, "Intermediate endpoint must be delivered");
        timer.handle(start + 90 * millisecond);
        check(transitions.equals(List.of("AB", "BC")) && value == 90, "Late pulses must carry over to the next edge");
        timer.handle(start + 300 * millisecond);
        check(!graph.isPlaying() && graph.getCurrentNode() == c && value == 300, "Both edges must finish on time");

        graph.play(b);
        timer = timer(graph);
        timer.handle(start);
        timer.handle(start + 50 * millisecond);
        double beforeReversal = value;
        graph.play(c);
        timer.handle(start + 50 * millisecond);
        timer.handle(start + 75 * millisecond);
        check(value > beforeReversal && value < 300, "Reversal must interpolate back to the start");
        timer.handle(start + 100 * millisecond);
        check(!graph.isPlaying() && value == 300, "Reversal must reach the original endpoint");

        graph.stopAndSetNode(a);
        transitions.clear();
        graph.play(c);
        timer = timer(graph);
        timer.handle(start);
        timer.handle(start + 350 * millisecond);
        check(graph.getCurrentNode() == b && value == 50, "A very late pulse must still deliver B");
        timer.handle(start + 370 * millisecond);
        check(transitions.equals(List.of("AB", "BC")) && !graph.isPlaying() && value == 300,
              "The next pulse must deliver C without extending the timeline");
        Platform.exit();
    }
}
