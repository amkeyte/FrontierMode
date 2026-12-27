package com.arryn.frontiermode.border.server.commands;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.suggestion.Suggestions;

import net.minecraft.commands.CommandSourceStack;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The Brigadier argument type of a Border selector. {@link BorderSelector#parse} does the parsing; this adds the
 * tab-completions. {@code FrontierRegisters.BORDER_SELECTOR} registers it, so a client can read the command tree.
 */
public final class BorderSelectorArgumentType
        implements ArgumentType<BorderSelectorResult> {

    public static BorderSelectorArgumentType selector() {
        return new BorderSelectorArgumentType();
    }

    @Override
    public BorderSelectorResult parse(StringReader reader)
            throws CommandSyntaxException {
        return BorderSelector.parse(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context,
            SuggestionsBuilder builder) {

        builder.suggest("@containing");
        builder.suggest("@coord");
        builder.suggest("@all");
        builder.suggest("@relevant");
        builder.suggest("@nearest");
        builder.suggest("@none");

        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of(
                "0",
                "@containing",
                "@coord 100 64 100",
                "@all"
        );
    }

    public static BorderSelectorResult getSelector(
            CommandContext<CommandSourceStack> ctx,
            String name) {
        return ctx.getArgument(name, BorderSelectorResult.class);
    }
}
