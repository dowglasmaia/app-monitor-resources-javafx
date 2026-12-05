package br.dev.dowglas.monitor.core.platform.lhm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/** Parses one JSON line written by {@code lhm-bridge.ps1}. */
public final class LhmParser {

    private final ObjectMapper mapper = new ObjectMapper();

    public LhmFrame parse(String line) throws JsonProcessingException {
        JsonNode root = mapper.readTree(line);
        JsonNode sensors = root.path("s");
        List<LhmReading> readings = new ArrayList<>(sensors.size());
        for (JsonNode s : sensors) {
            readings.add(new LhmReading(
                    s.path("h").asText(""),
                    s.path("n").asText(""),
                    s.path("k").asText(""),
                    s.path("s").asText(""),
                    s.path("v").asDouble(Double.NaN)));
        }
        return new LhmFrame(root.path("t").asLong(0), root.path("admin").asBoolean(false), readings);
    }
}
