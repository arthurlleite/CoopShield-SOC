package com.coopshield.soc.dataprotection.application;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Cofre em memoria para testes unitarios. */
public class InMemoryTokenVault implements TokenVault {

    public final Map<String, VaultEntry> entries = new ConcurrentHashMap<>();

    @Override
    public boolean contains(String token) {
        return entries.containsKey(token);
    }

    @Override
    public void storeIfAbsent(VaultEntry entry) {
        entries.putIfAbsent(entry.token(), entry);
    }

    @Override
    public Optional<VaultEntry> find(String token) {
        return Optional.ofNullable(entries.get(token));
    }
}
