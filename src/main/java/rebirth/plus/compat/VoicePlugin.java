package rebirth.plus.compat;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import rebirth.plus.RebirthPlus;
import rebirth.plus.server.Calls;

import java.util.UUID;

/**
 * Lien avec Simple Voice Chat (charge UNIQUEMENT par Simple Voice Chat quand il est installe).
 * Un appel = un groupe prive « isole » a deux : on s'entend de partout, et seulement entre nous.
 */
@ForgeVoicechatPlugin
public class VoicePlugin implements VoicechatPlugin {
    private static VoicechatServerApi api;

    @Override public String getPluginId() { return RebirthPlus.MODID; }

    @Override public void initialize(VoicechatApi a) {
        Calls.VOICE = new Calls.Voice() {
            public boolean ready() { return api != null; }

            public void join(UUID a1, UUID b1, String name) {
                if (api == null) return;
                Group g = api.groupBuilder()
                        .setName(name + " " + Long.toString(System.nanoTime() % 100000, 36))
                        .setPassword(UUID.randomUUID().toString())
                        .setPersistent(false)
                        .setType(Group.Type.ISOLATED)
                        .build();
                for (UUID u : new UUID[]{a1, b1}) {
                    VoicechatConnection c = api.getConnectionOf(u);
                    if (c != null) c.setGroup(g);
                }
            }

            public void joinAll(java.util.Collection<UUID> us, String name) {
                if (api == null) return;
                Group g = api.groupBuilder()
                        .setName(name + " " + Long.toString(System.nanoTime() % 100000, 36))
                        .setPassword(UUID.randomUUID().toString())
                        .setPersistent(false)
                        .setType(Group.Type.ISOLATED)
                        .build();
                for (UUID u : us) {
                    VoicechatConnection c = api.getConnectionOf(u);
                    if (c != null) c.setGroup(g);
                }
            }

            public void leave(UUID u) {
                if (api == null) return;
                VoicechatConnection c = api.getConnectionOf(u);
                if (c != null) c.setGroup(null);
            }
        };
        RebirthPlus.LOG.info("[REBIRTH+] Simple Voice Chat detecte : appels telephoniques avec la voix");
    }

    @Override public void registerEvents(EventRegistration r) {
        r.registerEvent(VoicechatServerStartedEvent.class, e -> api = e.getVoicechat());
    }
}
