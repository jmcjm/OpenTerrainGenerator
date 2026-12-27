package io.github.jmcjm.bte.client.preview;

import org.joml.Matrix4f;
import org.joml.Vector3f;

public class OrbitCamera {

    private float theta;      // azimuth (radians)
    private float phi;        // elevation (radians)
    private float zoom = 1;   // of the distance from which everything can be seen
    private final Vector3f target = new Vector3f();

    private static final float PHI_MIN = 0.1f;
    private static final float PHI_MAX = (float) (Math.PI - 0.1);
    private static final float DIST_MIN = 1f;
    private static final float DIST_MAX = 5000f;
    private static final float FOV = (float) Math.toRadians(45);
    /** From a corner, where a box is at its widest. */
    private static final float THETA = (float) (Math.PI / 4);
    private static final float PHI = (float) (Math.PI / 3);
    private static final float MARGIN = 1.04f;

    private final Vector3f halfSize = new Vector3f(20);
    private float aspectRatio = 1;

    public OrbitCamera() {
        theta = THETA;
        phi = PHI;
    }

    public void rotate(float dTheta, float dPhi) {
        theta += dTheta;
        phi = Math.clamp(phi + dPhi, PHI_MIN, PHI_MAX);
    }

    public void zoom(float delta) {
        float fitted = fittedDistance();
        zoom = Math.clamp(fitted * zoom * (1f - delta * 0.001f), DIST_MIN, DIST_MAX) / fitted;
    }

    /** Shows a whole box, as large as the picture allows. */
    public void fitTo(Vector3f from, Vector3f to) {
        new Vector3f(to).sub(from).mul(0.5f, halfSize);
        target.set(from).add(halfSize);
        zoom = 1;
    }

    /** Width by height of the picture. What was fitted into another one fits into this one too, with the zoom of the user. */
    public void setAspectRatio(float aspectRatio) {
        this.aspectRatio = aspectRatio;
    }

    private float fittedDistance() {
        float up = (float) Math.tan(FOV / 2), side = up * aspectRatio;
        // In the first direction of view, so that the distance stays the same while the picture turns.
        Matrix4f view = new Matrix4f().lookAt(direction(THETA, PHI), new Vector3f(), new Vector3f(0, 1, 0));
        float distance = 0;
        for (int corner = 0; corner < 8; corner++) {
            Vector3f seen = view.transformDirection(new Vector3f((corner & 1) == 0 ? halfSize.x : -halfSize.x,
                (corner & 2) == 0 ? halfSize.y : -halfSize.y, (corner & 4) == 0 ? halfSize.z : -halfSize.z));
            distance = Math.max(distance, seen.z + MARGIN * Math.max(Math.abs(seen.x) / side, Math.abs(seen.y) / up));
        }
        return Math.clamp(distance, DIST_MIN, DIST_MAX);
    }

    private static Vector3f direction(float theta, float phi) {
        return new Vector3f((float) (Math.sin(phi) * Math.cos(theta)), (float) Math.cos(phi), (float) (Math.sin(phi) * Math.sin(theta)));
    }

    public Vector3f getEyePosition() {
        return direction(theta, phi).mul(fittedDistance() * zoom).add(target);
    }

    public Matrix4f getViewMatrix() {
        Vector3f eye = getEyePosition();
        return new Matrix4f().lookAt(eye, target, new Vector3f(0, 1, 0));
    }

    /**
     * Projection for MC 26.3's reversed-Z depth (depth cleared to 0, GREATER_THAN_OR_EQUAL test):
     * near/far are swapped exactly like net.minecraft.client.renderer.Projection#getMatrix.
     */
    public Matrix4f getProjectionMatrixReversedZ(boolean zZeroToOne) {
        return new Matrix4f().setPerspective(FOV, aspectRatio, 10000f, 0.1f, zZeroToOne);
    }

    public void setTheta(float theta) { this.theta = theta; }

    public void setPhi(float phi) { this.phi = Math.max(PHI_MIN, Math.min(PHI_MAX, phi)); }
}
