package io.github.jmcjm.bte.shared.time;

import com.mojang.serialization.Codec;
import io.github.jmcjm.bte.constants.Constants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/**
 * The game rules of a dimension that has its own time but no rules from BTE. Fabric and NeoForge have one set of rules
 * for all such dimensions; {@code advance_time} is the dimension's own here, every other rule stays the common one.
 */
public final class OwnTimeRules extends GameRules {

    static final Identifier FILE = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "advance_time");

    private final GameRules common;
    private final Rule rule;

    public OwnTimeRules(GameRules common, ServerLevel level) {
        super(List.of());
        this.common = common;
        Rule saved = level.getDataStorage().get(Rule.TYPE);
        if (saved == null) {
            saved = new Rule(common.get(ADVANCE_TIME));
            level.getDataStorage().set(Rule.TYPE, saved);
        }
        this.rule = saved;
    }

    @Override
    public Stream<GameRule<?>> availableRules() {
        return this.common.availableRules();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(GameRule<T> gameRule) {
        return gameRule == ADVANCE_TIME ? (T) (Boolean) this.rule.advances : this.common.get(gameRule);
    }

    @Override
    public <T> void set(GameRule<T> gameRule, T value, @Nullable MinecraftServer server) {
        if (gameRule != ADVANCE_TIME) {
            this.common.set(gameRule, value, server);
            return;
        }
        this.rule.advances = (Boolean) value;
        this.rule.setDirty();
        if (server != null) {
            server.onGameRuleChanged(gameRule, value);
        }
    }

    @Override
    public GameRules copy(FeatureFlagSet enabledFeatures) {
        GameRules copy = this.common.copy(enabledFeatures);
        copy.set(ADVANCE_TIME, this.rule.advances, null);
        return copy;
    }

    @Override
    public void visitGameRuleTypes(GameRuleTypeVisitor visitor) {
        this.common.visitGameRuleTypes(visitor);
    }

    private static final class Rule extends SavedData {
        // The data fixer of the command storage leaves the content alone.
        static final SavedDataType<Rule> TYPE = new SavedDataType<>(FILE,
                () -> new Rule(true), Codec.BOOL.fieldOf("advance_time").codec().xmap(Rule::new, rule -> rule.advances), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

        private boolean advances;

        private Rule(boolean advances) {
            this.advances = advances;
        }
    }
}
