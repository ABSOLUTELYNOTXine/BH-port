package com.absolutelynotxine.boh.client.bedrock;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.ArrayList;
import java.util.List;

public final class SourceBedrockVisibility {
    private SourceBedrockVisibility() {
    }

    public record BoneState(GeoBone bone, boolean hidden, boolean childrenHidden) {
    }

    public static List<BoneState> capture(BakedGeoModel model) {
        List<BoneState> states = new ArrayList<>();
        for (GeoBone bone : model.topLevelBones()) {
            captureRecursive(bone, states);
        }
        return states;
    }

    public static void restore(List<BoneState> states) {
        for (BoneState state : states) {
            state.bone().setHidden(state.hidden());
            state.bone().setChildrenHidden(state.childrenHidden());
        }
    }

    public static void apply(BakedGeoModel model, BedrockAssetCatalog.TexturePass pass) {
        if (pass == null) return;
        for (GeoBone bone : model.topLevelBones()) {
            applyRecursive(bone, pass, false);
        }
    }

    private static void applyRecursive(
            GeoBone bone,
            BedrockAssetCatalog.TexturePass pass,
            boolean inheritedVisible
    ) {
        boolean selected = inheritedVisible || pass.visibleBones().contains(bone.getName());
        boolean hasSelectedDescendant = hasVisibleDescendant(bone, pass.visibleBones());

        if (pass.hideUnlistedBones()) {
            if (selected || hasSelectedDescendant) {
                bone.setHidden(false);
                bone.setChildrenHidden(false);
            } else {
                bone.setHidden(true);
            }
        }
        if (pass.hiddenBones().contains(bone.getName())) bone.setHidden(true);
        if (pass.visibleBones().contains(bone.getName())) bone.setHidden(false);

        for (GeoBone child : bone.getChildBones()) {
            applyRecursive(child, pass, selected);
        }
    }

    private static boolean hasVisibleDescendant(GeoBone bone, java.util.Set<String> visibleBones) {
        for (GeoBone child : bone.getChildBones()) {
            if (visibleBones.contains(child.getName()) || hasVisibleDescendant(child, visibleBones)) return true;
        }
        return false;
    }

    private static void captureRecursive(GeoBone bone, List<BoneState> states) {
        states.add(new BoneState(bone, bone.isHidden(), bone.isHidingChildren()));
        for (GeoBone child : bone.getChildBones()) captureRecursive(child, states);
    }
}
