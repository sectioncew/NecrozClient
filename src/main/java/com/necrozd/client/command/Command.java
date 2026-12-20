package com.necrozd.client.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Base class for all '.' chat commands.
 */
public abstract class Command {

    private final String name;
    private final String usage;
    private final String descriptionEn;
    private final String descriptionRu;
    private final List<String> aliases;

    protected Command(String name, String usage,
                      String descriptionEn, String descriptionRu,
                      String... aliases) {
        this.name = name;
        this.usage = usage;
        this.descriptionEn = descriptionEn;
        this.descriptionRu = descriptionRu;
        List<String> aliasList = new ArrayList<>();
        for (String a : aliases) {
            if (a != null && !a.isEmpty()) {
                aliasList.add(a.toLowerCase(Locale.ROOT));
            }
        }
        this.aliases = Collections.unmodifiableList(aliasList);
    }

    public String name() {
        return name;
    }

    public String usage() {
        return usage;
    }

    public String descriptionEn() {
        return descriptionEn;
    }

    public String descriptionRu() {
        return descriptionRu;
    }

    public String description() {
        return com.necrozd.client.core.Lang.isRussian() ? descriptionRu : descriptionEn;
    }

    public List<String> aliases() {
        return aliases;
    }

    /**
     * Returns true if the given token matches either the command name or any alias.
     * Comparison is case-insensitive.
     */
    public boolean matches(String token) {
        if (token == null) return false;
        String t = token.toLowerCase(Locale.ROOT);
        if (name.toLowerCase(Locale.ROOT).equals(t)) return true;
        for (String alias : aliases) {
            if (alias.equals(t)) return true;
        }
        return false;
    }

    public abstract void execute(String[] args);
}