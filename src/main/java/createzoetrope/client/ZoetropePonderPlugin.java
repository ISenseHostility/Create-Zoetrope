package createzoetrope.client;

import com.zurrtum.create.client.infrastructure.ponder.AllCreatePonderTags;
import com.zurrtum.create.client.ponder.api.registration.PonderPlugin;
import com.zurrtum.create.client.ponder.api.registration.PonderSceneRegistrationHelper;
import com.zurrtum.create.client.ponder.api.registration.PonderTagRegistrationHelper;

import createzoetrope.CreateZoetrope;
import net.minecraft.resources.Identifier;

public class ZoetropePonderPlugin implements PonderPlugin {
    private static final Identifier ZOETROPE = CreateZoetrope.id("zoetrope");
    private static final Identifier PROJECTION_LENS = CreateZoetrope.id("projection_lens");
    private static final Identifier PROJECTION_SCREEN = CreateZoetrope.id("projection_screen");

    @Override
    public String getModId() {
        return CreateZoetrope.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<Identifier> helper) {
        helper.addStoryBoard(ZOETROPE, "zoetrope", ZoetropeScenes::animating, AllCreatePonderTags.KINETIC_APPLIANCES);
        helper.forComponents(ZOETROPE, PROJECTION_LENS).addStoryBoard("projection_lens", ZoetropeScenes::projecting);
        helper.forComponents(PROJECTION_SCREEN, PROJECTION_LENS).addStoryBoard("projection_screen", ZoetropeScenes::screening);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<Identifier> helper) {
        helper.addToTag(AllCreatePonderTags.KINETIC_APPLIANCES).add(ZOETROPE);
    }
}
