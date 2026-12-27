package io.github.jmcjm.bte.config.yaml;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import io.github.jmcjm.bte.util.Color;
import io.github.jmcjm.bte.util.biome.ColorThreshold;

import java.io.IOException;

public class ColorThresholdSerializer extends JsonSerializer<ColorThreshold> {
    @Override
    public void serialize(ColorThreshold value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        gen.writeStartObject();
        // Serialize the color using the custom ColorSettingSerializer
        gen.writeFieldName("color");
        serializers.findValueSerializer(Color.class).serialize(value.getColor(), gen, serializers);
        // Serialize the maxNoise field
        gen.writeNumberField("maxNoise", value.getMaxNoise());
        gen.writeEndObject();
    }
}
