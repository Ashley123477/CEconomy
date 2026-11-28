package com.ashley.ceconomy.trades;

/** One-time JVM bootstrap. */
public final class TestSupport {
    private static volatile boolean done;

    private TestSupport() {}

    public static void ensureBootstrapped() {
        if (done) {
            return;
        }
        synchronized (TestSupport.class) {
            if (done) {
                return;
            }
            net.neoforged.fml.loading.LoadingModList.of(
                    java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
            net.minecraft.SharedConstants.setVersion(new net.minecraft.WorldVersion() {
                @Override
                public net.minecraft.world.level.storage.DataVersion getDataVersion() {
                    return new net.minecraft.world.level.storage.DataVersion(3953); // 1.21.1
                }

                @Override
                public String getId() {
                    return "1.21.1";
                }

                @Override
                public String getName() {
                    return "1.21.1";
                }

                @Override
                public int getProtocolVersion() {
                    return 767;
                }

                @Override
                public int getPackVersion(net.minecraft.server.packs.PackType packType) {
                    return 47;
                }

                @Override
                public java.util.Date getBuildTime() {
                    return new java.util.Date(0L);
                }

                @Override
                public boolean isStable() {
                    return true;
                }
            });
            net.minecraft.server.Bootstrap.bootStrap();
            done = true;
        }
    }
}
