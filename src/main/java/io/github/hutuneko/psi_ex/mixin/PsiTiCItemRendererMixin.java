package io.github.hutuneko.psi_ex.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.hutuneko.psi_ex.item.TiCCAD;
import io.github.hutuneko.psi_ex.item.TiCGPTCAD;
import moffy.ticex.client.CustomTinkerRenders;
import moffy.ticex.client.providers.ShaderProvider;
import moffy.ticex.client.providers.context.ItemRenderContext;
import moffy.ticex.client.render.ToolRenders;
import moffy.ticex.client.shaders.ShaderToolQuad;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.ArrayList;

@Mixin(value = ItemRenderer.class, priority = 1700)
public abstract class PsiTiCItemRendererMixin {

    @Inject(at = @At("HEAD"), method = "render", cancellable = true)
    public void renderPsiTiCWithShader(
            ItemStack pItemStack,
            ItemDisplayContext pDisplayContext,
            boolean pLeftHand,
            PoseStack pPoseStack,
            MultiBufferSource pBuffer,
            int pCombinedLight,
            int pCombinedOverlay,
            BakedModel pModel,
            CallbackInfo ci
    ) {
        if (!ModList.get().isLoaded("ticex"))return;
        if (!(pItemStack.getItem() instanceof TiCCAD) && !(pItemStack.getItem() instanceof TiCGPTCAD)) {
            return;
        }

        if (!CustomTinkerRenders.shouldRenderWithShader(pItemStack)) {
            return;
        }

        var materialShaders = CustomTinkerRenders.collectShadersForMaterials(pItemStack);
        if (materialShaders.isEmpty()) {
            return;
        }

        var itemRenderContext = new ItemRenderContext(
                pItemStack,
                pDisplayContext,
                pLeftHand,
                pPoseStack,
                pBuffer,
                pCombinedLight,
                pCombinedOverlay
        );

        materialShaders.forEach((materialId, shaderProvider) -> {
            shaderProvider.prepareRenderItem(itemRenderContext);
            shaderProvider.prepareRenderMaterial(materialId);
        });

        ToolStack tool = ToolStack.from(pItemStack);
        var materials = tool.getMaterials();
        var seenList = new ArrayList<ShaderProvider.Tool>();

        CustomTinkerRenders.renderQuadsTasks(
                pItemStack,
                pPoseStack,
                pModel,
                pDisplayContext,
                pLeftHand,
                (renderType, quads) -> {
                    if (quads.isEmpty()) {
                        return java.util.Collections.emptyList();
                    }

                    var wrappedQuads = quads.stream()
                            .map(quad -> psi_ex_1_20_1$wrapQuadWithShader(quad, materials.getList(), materialShaders))
                            .toList();

                    return ToolRenders.prepareRenderTasks(
                            renderType,
                            wrappedQuads,
                            itemRenderContext,
                            null,
                            seenList
                    );
                }
        );

        ci.cancel();
    }

    @Unique
    private static BakedQuad psi_ex_1_20_1$wrapQuadWithShader(
            BakedQuad quad,
            java.util.List<slimeknights.tconstruct.library.materials.definition.MaterialVariant> materials,
            java.util.Map<MaterialVariantId, ShaderProvider.Tool> materialShaders
    ) {
        int tintIndex = quad.getTintIndex();

        if (tintIndex == -1) {
            return quad;
        }

        if (tintIndex > 0 && tintIndex < materials.size()) {
            MaterialVariantId material = materials.get(tintIndex-1).getVariant();
            ShaderProvider.Tool provider = materialShaders.get(material);

            if (provider != null) {
                return new ShaderToolQuad.Material(quad, provider, material);
            }
        }

        return quad;
    }
}