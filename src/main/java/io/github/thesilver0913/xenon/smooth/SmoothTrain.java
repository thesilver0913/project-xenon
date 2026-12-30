package io.github.thesilver0913.xenon.smooth;

/** 車両のEntityに足した、届いた位置の入れ物 */
public interface SmoothTrain {

    TrainMotion xenon$motion();

    /** この位置へ、元の寄せ方で3tickかけて寄せ始める */
    void xenon$moveTo(double x, double y, double z, float yaw, float pitch);
}
