package com.goodcontent.crossmodfixes.compat.deepvoid;

/** Source SDK and production SRG bridges are mutually exclusive, never alias fallbacks. */
public final class DeepVoidMetadataNamespace {
    private DeepVoidMetadataNamespace() { }

    public static boolean applies(String mixinClassName, boolean production) {
        return switch (mixinClassName) {
            case "com.goodcontent.crossmodfixes.mixin.deepvoid.TemplateMetadataAccessor",
                 "com.goodcontent.crossmodfixes.mixin.deepvoid.RegionWriteRadiusAccessor",
                 "com.goodcontent.crossmodfixes.mixin.deepvoid.IgnoreMetadataAccessor" -> !production;
            case "com.goodcontent.crossmodfixes.mixin.deepvoid.TemplateMetadataSrgAccessor",
                 "com.goodcontent.crossmodfixes.mixin.deepvoid.RegionWriteRadiusSrgAccessor",
                 "com.goodcontent.crossmodfixes.mixin.deepvoid.IgnoreMetadataSrgAccessor" -> production;
            default -> true;
        };
    }
}
