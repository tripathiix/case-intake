package com.caseintake.config;

import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Binds caseintake.* paths as plain file-system paths. Without it, in a web application Spring resolves them
 * as servlet-context resources and rejects relative paths such as ../catalog/field_catalog.json.
 */
@Component
@ConfigurationPropertiesBinding
public class PathConverter implements Converter<String, Path> {

    @Override
    public Path convert(String source) {
        return Path.of(source);
    }
}
