package createzoetrope.client;

import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;

import createzoetrope.CreateZoetrope;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class ZoetropePonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return CreateZoetrope.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        ResourceLocation zoetrope = CreateZoetrope.ZOETROPE.getId();
        ResourceLocation lens = CreateZoetrope.PROJECTION_LENS.getId();
        ResourceLocation screen = CreateZoetrope.PROJECTION_SCREEN.getId();
        helper.addStoryBoard(zoetrope, "zoetrope", ZoetropeScenes::animating, AllCreatePonderTags.KINETIC_APPLIANCES);
        helper.forComponents(zoetrope, lens).addStoryBoard("projection_lens", ZoetropeScenes::projecting);
        helper.forComponents(screen, lens).addStoryBoard("projection_screen", ZoetropeScenes::screening);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addToTag(AllCreatePonderTags.KINETIC_APPLIANCES).add(CreateZoetrope.ZOETROPE.getId());
    }
}
