package dev.sableprops;

import java.lang.reflect.Method;

/** Optional public API lookup; no More Gels classes enter our load-time signatures. */
final class MoreGelsApi {
    private MoreGelsApi() {}

    static Method method(String name, String previousOwner, String previousName, Class<?>... parameters) {
        try {
            return Class.forName("net.moregels.api.GelApi").getMethod(name, parameters);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            try {
                return Class.forName(previousOwner).getMethod(previousName, parameters);
            } catch (ReflectiveOperationException | LinkageError absent) {
                return null;
            }
        }
    }
}
