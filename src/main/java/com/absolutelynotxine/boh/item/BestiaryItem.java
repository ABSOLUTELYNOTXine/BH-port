package com.absolutelynotxine.boh.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;

import java.util.List;

public final class BestiaryItem extends WrittenBookItem {
    private static final List<String> PAGES = List.of(
            "BEASTS OF THE HORIZON\nField Guide\n\nA field reference to the prehistoric species of this world.",
            "DODO\nA ground-dwelling island bird. Dodos accept glistering melon slices. Their eggs require time to incubate.",
            "DUNKLEOSTEUS\nA heavily armoured prehistoric fish. It is territorial and can seize prey while swimming.",
            "BALUAR\nA small omnivorous creature. It feeds on berries and shelters its eggs in a protected nest.",
            "CRAB\nA shoreline scavenger. It may bury itself in loose sand when a threat approaches.",
            "GALLIMIMUS\nA fast-running herbivore. It is wary of predators and lays eggs that incubate over time.",
            "GRAN ALCA\nA large coastal bird adapted to both land and water. It swims and searches for fish.",
            "LAMBEOSAURUS\nA large herbivore with a prominent head crest. It grazes and can be ridden when tamed.",
            "MAIP\nA large nocturnal predator. Adults rest during the day and become active after nightfall.",
            "MAJUNGASAURUS\nA large terrestrial predator that hunts nearby animals.",
            "MICRORAPTOR\nA small feathered dinosaur. Its light frame and wing surfaces help it move through wooded terrain.",
            "PEBASICONCHA\nA small shelled creature. It withdraws into its shell when struck and leaves a temporary trail while moving.",
            "POSTOSUCHUS\nA large terrestrial predator that hunts nearby animals.",
            "HUTARAPTOR\nAn agile predator that can be tamed with suitable food. Its attacks can cause bleeding.",
            "STENONICHUS\nA swift predator that can be tamed with meat and bone.",
            "THYLACINE\nA small-prey specialist. Young animals can be tamed with its preferred treat.",
            "ANUROGNATHUS\nA small flying insectivore. It rests beneath leafy canopies and becomes active at night.",
            "ARA\nA colourful flying bird. It feeds on seeds and can be tamed.",
            "HUEHUECANAUHTLUS\nA large flying reptile. Its long wings carry it between elevated perches.",
            "ICHTYORNIS\nA coastal flying bird that feeds on fish.",
            "ARCHELON\nA giant marine turtle. It returns to water and lays eggs on suitable sandy shores.",
            "DIPLOCAULUS\nAn amphibious aquatic animal with a distinctive wide head.",
            "PALA EONISCUM\nA small prehistoric fish that lives underwater.",
            "PLECIOSAURUS\nA large aquatic predator with a long neck. It can be tamed with pufferfish.",
            "SABERTOOTH SALMON\nA large predatory fish that hunts other aquatic creatures.",
            "SACABAMBASPIS\nA small fish that may flop toward nearby water if stranded.",
            "SLOVENICUS\nA small aquatic animal that searches soft underwater ground for food.",
            "THORACOPTERUS\nA flying fish that can leap from the water and glide above the surface.",
            "ITEMS\nGolden Pufferfish grants temporary water breathing. The Lambeosaurus Axe can briefly impair a target after consecutive hits. The Sabertooth Harpoon is most effective in wet conditions."
    );

    public BestiaryItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.hasTag()) {
            CompoundTag tag = new CompoundTag();
            ListTag pages = new ListTag();
            for (String page : PAGES) {
                pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
            }
            tag.put("pages", pages);
            tag.putString("title", "Beasts of the Horizon");
            tag.putString("author", "Field Guide");
            tag.putInt("generation", 0);
            stack.setTag(tag);
        }
        return super.use(level, player, hand);
    }
}
