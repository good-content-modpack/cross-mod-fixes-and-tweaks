package com.goodcontent.crossmodfixes.compat.arsnouveau;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAccelerate;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Transfer one parchment to one blank implement. Vanilla owns consumption, including shift-clicks. */
public final class InventoryInscription extends CustomRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, BetterContentFixes.MOD_ID);
    private static final RegistryObject<RecipeSerializer<InventoryInscription>> SERIALIZER =
            SERIALIZERS.register("inventory_inscription", () -> new SimpleCraftingRecipeSerializer<>(InventoryInscription::new));
    private static final ResourceLocation HORN = ResourceLocation.fromNamespaceAndPath("ars_elemental", "spell_horn");

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }

    private InventoryInscription(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER.get(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return !inscribe(grid).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        return inscribe(grid);
    }

    private static ItemStack inscribe(CraftingContainer grid) {
        ItemStack tool = ItemStack.EMPTY, parchment = ItemStack.EMPTY;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack item = grid.getItem(i);
            if (item.isEmpty()) continue;
            if (item.is(ItemsRegistry.SPELL_PARCHMENT.asItem())) {
                if (!parchment.isEmpty()) return ItemStack.EMPTY;
                parchment = item;
            } else {
                if (!tool.isEmpty() || item.getCount() != 1) return ItemStack.EMPTY;
                tool = item;
            }
        }
        if (tool.isEmpty() || parchment.isEmpty() || !parchment.hasTag()) return ItemStack.EMPTY;
        boolean wand = tool.is(ItemsRegistry.WAND.asItem());
        boolean horn = HORN.equals(BuiltInRegistries.ITEM.getKey(tool.getItem()));
        boolean self = horn || tool.is(ItemsRegistry.ENCHANTERS_MIRROR.asItem());
        if (!wand && !self && !tool.is(ItemsRegistry.SPELL_BOW.asItem())) return ItemStack.EMPTY;

        // Bound the native decoder and reject lost/unknown parts instead of silently changing a spell.
        int size = storedSize(parchment);
        if (size < 1 || size > 10 || storedSize(tool) != 0) return ItemStack.EMPTY;
        try {
            // The ItemStack constructor creates NBT. Only use it on a copy, never on a live grid slot.
            var source = new SpellCaster(parchment.getTag());
            var spell = source.getSpell();
            if (spell.recipe.size() != size) return ItemStack.EMPTY;
            var parts = new ArrayList<>(spell.recipe);
            if (!prepare(parts, wand, self, horn)) return ItemStack.EMPTY;
            var output = tool.copy();
            var caster = new SpellCaster(output);
            if (caster.getCurrentSlot() != 0 || !caster.getSpell().isEmpty()) return ItemStack.EMPTY;
            if (source.isSpellHidden()) {
                caster.setHiddenRecipe(source.getHiddenRecipe());
                caster.setSpellHidden(true);
            }
            caster.setSpell(spell.setRecipe(parts));
            return output;
        } catch (ResourceLocationException invalidPart) {
            return ItemStack.EMPTY;
        }
    }

    private static int storedSize(ItemStack stack) {
        CompoundTag caster = stack.getTagElement("ars_nouveau:caster");
        if (caster == null) return 0;
        return caster.getCompound("spells").getCompound("spell0").getCompound("recipe").getInt("size");
    }

    private static boolean prepare(List<AbstractSpellPart> parts, boolean wand, boolean self, boolean horn) {
        // Normalize the form once. The wand's normal scribing path would turn mining into a projectile.
        AbstractCastMethod form = self ? MethodSelf.INSTANCE : MethodProjectile.INSTANCE;
        if (parts.get(0) instanceof AbstractCastMethod supplied) {
            if (wand && supplied == MethodTouch.INSTANCE) form = supplied;
            if (supplied != form || !supplied.isEnabled()) return false;
            parts.remove(0);
        }
        if (parts.stream().anyMatch(AbstractCastMethod.class::isInstance)
                || parts.stream().noneMatch(AbstractEffect.class::isInstance)) return false;
        if (wand && form == MethodProjectile.INSTANCE) parts.add(0, AugmentAccelerate.INSTANCE);
        // Ars Elemental resolves the horn's effects directly on each target, without a form.
        if (!horn) parts.add(0, form);
        if (parts.stream().anyMatch(part -> !part.isEnabled())) return false;
        var api = ArsNouveauAPI.getInstance();
        return api.getSpellCraftingSpellValidator().validate(parts).isEmpty()
                && (horn || api.getSpellCastingSpellValidator().validate(parts).isEmpty());
    }
}
