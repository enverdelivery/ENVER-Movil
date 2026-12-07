# Reglas R8 de ENVER (DevSecOps Fase 2, 2026-12-07).
# Se aplican SOLO a release (isMinifyEnabled = true). Las bibliotecas
# (Compose, MapLibre, Firebase, Play Services) aportan sus propias reglas de
# consumidor; el Manifest conserva automáticamente Activity, Service, Provider
# y Application declarados.

# --- Supresión de logs en release (defensa en profundidad) -------------------
# AuthGraph.registroDiagnostico ya no escribe en release; además, R8 elimina las
# llamadas de depuración que pudieran quedar. Log.w/Log.e no se tocan: no hay
# ninguno en el código de producción (SecurityLogsTest) y quitarlos ocultaría
# errores reales de bibliotecas.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static boolean isLoggable(java.lang.String, int);
}

# --- Enums persistidos por nombre ---------------------------------------------
# PuntosProgreso guarda y relee RolEstadistica/EtapaPedido con valueOf(name) en
# SharedPreferences. name() usa el literal original (R8 no lo cambia), pero se
# conservan explícitamente para que un libro guardado por una versión siga
# siendo legible por la siguiente.
-keepclassmembers enum com.uttt.enverdelivery.app.data.estadisticas.RolEstadistica {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.uttt.enverdelivery.app.data.pedido.EtapaPedido {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Trazas de fallos legibles ------------------------------------------------
# Conserva archivo y línea en las trazas (se desofuscan con mapping.txt, que
# se genera en app/build/outputs/mapping/release/ y NO se distribuye).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
