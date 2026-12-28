package com.goodcontent.crossmodfixes;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

final class ModDependencyAssertions {
    private ModDependencyAssertions() {}

    static void assertOptional(String source, String id, String range, String ordering, String side) {
        var manifest = TomlFormat.instance().createParser().parse(source.replace("${mod_id}", "cross_mod_fixes"));
        List<UnmodifiableConfig> entries = manifest.get(List.of("dependencies", "cross_mod_fixes"));
        var matched = entries.stream().filter(x -> id.equals(x.get("modId"))).toList();
        assertEquals(1, matched.size(), "Expected one dependency declaration for " + id);
        var entry = matched.get(0);
        assertEquals(false, entry.get("mandatory"));
        assertEquals(range, entry.get("versionRange"));
        assertEquals(ordering, entry.get("ordering"));
        assertEquals(side, entry.get("side"));
    }
}
