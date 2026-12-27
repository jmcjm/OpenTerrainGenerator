package io.github.jmcjm.bte.client.preview;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertTrue;

class OrbitCameraTest {

    // The shape of the picture changes with the window, after the box was fitted into another one.
    @ParameterizedTest
    @CsvSource({ "64, 40, 64, 0.76", "64, 40, 64, 0.88", "64, 140, 64, 0.88", "64, 40, 64, 2.2", "128, 270, 128, 2.36", "3, 30, 3, 1", "20, 4, 9, 1.5" })
    void aBoxFillsThePictureAndIsNotCutOff(float x, float y, float z, float aspectRatio) {
        OrbitCamera camera = new OrbitCamera();
        camera.setAspectRatio(1);
        Vector3f from = new Vector3f(100, 60, -30), to = new Vector3f(from).add(x, y, z);
        camera.fitTo(from, to);
        camera.setAspectRatio(aspectRatio);

        Matrix4f projection = camera.getProjectionMatrixReversedZ(true).mul(camera.getViewMatrix());
        float reached = 0;
        for (int corner = 0; corner < 8; corner++) {
            Vector3f seen = projection.transformProject(new Vector3f((corner & 1) == 0 ? from.x : to.x, (corner & 2) == 0 ? from.y : to.y, (corner & 4) == 0 ? from.z : to.z));
            reached = Math.max(reached, Math.max(Math.abs(seen.x), Math.abs(seen.y)));
        }
        assertTrue(reached <= 1 && reached > 0.9, "reaches " + reached);
    }
}
