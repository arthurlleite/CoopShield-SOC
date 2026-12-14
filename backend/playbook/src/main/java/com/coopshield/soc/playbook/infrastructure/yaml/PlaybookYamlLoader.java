package com.coopshield.soc.playbook.infrastructure.yaml;

import com.coopshield.soc.playbook.domain.InvalidPlaybookException;
import com.coopshield.soc.playbook.domain.Playbook;
import com.coopshield.soc.playbook.domain.PlaybookActionType;
import com.coopshield.soc.playbook.domain.PlaybookStep;
import com.coopshield.soc.playbook.domain.ResponsePhase;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Carrega o catalogo de playbooks de {@code classpath:playbooks/*.yaml} -
 * mesmo motivo de {@code DetectionRuleYamlLoader} para viver em
 * {@code src/main/resources} deste modulo (o build Docker do backend so
 * inclui {@code backend/}). Qualquer arquivo invalido, ou dois arquivos com
 * o mesmo {@code id}, lancam {@link InvalidPlaybookException} e impedem a
 * aplicacao de subir.
 */
public class PlaybookYamlLoader {

    public static final String DEFAULT_LOCATION_PATTERN = "classpath:playbooks/*.yaml";

    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());
    private final String locationPattern;

    public PlaybookYamlLoader() {
        this(DEFAULT_LOCATION_PATTERN);
    }

    public PlaybookYamlLoader(String locationPattern) {
        this.locationPattern = locationPattern;
    }

    public List<Playbook> loadAll() {
        Resource[] resources;
        try {
            resources = new PathMatchingResourcePatternResolver().getResources(locationPattern);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to scan " + locationPattern, e);
        }
        if (resources.length == 0) {
            throw new IllegalStateException("No playbook found at " + locationPattern);
        }
        return load(Arrays.asList(resources));
    }

    public List<Playbook> load(List<Resource> resources) {
        List<Playbook> playbooks = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Resource resource : resources) {
            Playbook playbook = load(resource);
            if (!ids.add(playbook.id())) {
                throw new InvalidPlaybookException(resourceName(resource), "duplicate playbook id " + playbook.id());
            }
            playbooks.add(playbook);
        }
        playbooks.sort(Comparator.comparing(Playbook::id));
        return List.copyOf(playbooks);
    }

    private Playbook load(Resource resource) {
        String resourceName = resourceName(resource);
        PlaybookYamlDocument document;
        try (InputStream input = resource.getInputStream()) {
            document = yamlMapper.readValue(input, PlaybookYamlDocument.class);
        } catch (IOException e) {
            throw new InvalidPlaybookException(resourceName, "could not parse YAML: " + e.getMessage());
        }
        if (document == null) {
            throw new InvalidPlaybookException(resourceName, "empty document");
        }
        if (document.steps() == null || document.steps().isEmpty()) {
            throw new InvalidPlaybookException(resourceName, "steps must not be empty");
        }
        try {
            List<PlaybookStep> steps = document.steps().stream().map(PlaybookYamlLoader::toStep).toList();
            return new Playbook(document.id(), document.name(), trim(document.description()), document.scenario(),
                    document.version(), nullToEmpty(document.mitreTechniques()),
                    nullToEmpty(document.applicableRuleIds()), steps);
        } catch (RuntimeException e) {
            throw new InvalidPlaybookException(resourceName, e.getMessage());
        }
    }

    private static PlaybookStep toStep(PlaybookStepYamlDocument step) {
        if (step == null) {
            throw new IllegalArgumentException("step must not be null");
        }
        if (step.order() == null) {
            throw new IllegalArgumentException("step order is required: " + step.id());
        }
        return new PlaybookStep(step.id(), step.order(), parse(ResponsePhase.class, step.phase(), "phase"),
                parse(PlaybookActionType.class, step.actionType(), "actionType"), step.title(),
                trim(step.description()));
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid " + field + ": " + value);
        }
    }

    private static String trim(String value) {
        return value == null ? null : value.strip();
    }

    private static List<String> nullToEmpty(List<String> values) {
        return values == null ? List.of() : values;
    }

    private static String resourceName(Resource resource) {
        return resource.getFilename() == null ? resource.getDescription() : resource.getFilename();
    }
}
