package dev.codefixes.bench.core.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;

public final class PluginRegistry {
    private final Map<Class<?>, List<Object>> plugins = new LinkedHashMap<>();

    public <T> void register(Class<T> type, Collection<T> springBeans) {
        List<Object> list = plugins.computeIfAbsent(type, ignored -> new ArrayList<>());
        if (springBeans != null) {
            list.addAll(springBeans.stream().map(type::cast).toList());
        }
        for (T loaded : ServiceLoader.load(type)) {
            list.add(type.cast(loaded));
        }
    }

    public <T> List<T> list(Class<T> type) {
        return plugins.getOrDefault(type, List.of()).stream().map(type::cast).toList();
    }

    public <T> Optional<T> first(Class<T> type) {
        return list(type).stream().findFirst();
    }
}
