package io.github.jmcjm.bte.config.yaml;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.io.IOException;

public class LocalMaterialDataDeserializer extends JsonDeserializer<LocalMaterialData> {
    private final IMaterialReader materialReader;

    public LocalMaterialDataDeserializer(IMaterialReader materialReader) {
        this.materialReader = materialReader;
    }

    @Override
    public LocalMaterialData deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        String value = p.getText();
        try {
            return materialReader.readMaterial(value);
        } catch (InvalidConfigException e) {
            BTELog.error(LogCategory.CONFIGS, "Invalid material {}. Exception: {}", value, e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
