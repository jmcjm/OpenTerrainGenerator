package io.github.jmcjm.bte.shared.rules;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DimensionTravelTest {

    /** One column of blocks, the first one at the top, the last one at Y 0. */
    private record Column(List<BlockState> blocks) implements BlockGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.get(blocks.size() - 1 - pos.getY());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return blocks.size();
        }

        @Override
        public int getMinY() {
            return 0;
        }
    }

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
        "air air air stone stone, 2",
        "air air oak_leaves air air stone, 1",
        "air air stone air air stone, 4",
        "air air cactus air air stone, 1",
        "air air water stone air air stone, -",
        "air air lava stone air air stone, -",
        "air air kelp stone air air stone, -",
        "air air air air air, -",
    })
    void groundIsTheHighestPlaceAboveAnyFluid(String blocks, Integer feet) {
        Column column = new Column(Arrays.stream(blocks.split(" "))
                .map(name -> BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name)).defaultBlockState()).toList());
        assertEquals(feet, DimensionTravel.groundIn(column, new BlockPos(0, column.getHeight() - 2, 0), 0));
    }
}
