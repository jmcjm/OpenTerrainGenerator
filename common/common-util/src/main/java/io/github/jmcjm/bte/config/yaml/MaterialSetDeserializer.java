package io.github.jmcjm.bte.config.yaml;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.io.IOException;

public class MaterialSetDeserializer extends JsonDeserializer<MaterialSet> {
    @Override
    public MaterialSet deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        String value = p.getText();
        MaterialSet materialSet = new MaterialSet();
        for (String blockName : StringHelper.readCommaSeperatedString(value))
        {
            try {
                materialSet.parseAndAdd(blockName);
            } catch (InvalidConfigException e) {
                throw new RuntimeException(e);
            }
        }
        return materialSet;
    }
}
