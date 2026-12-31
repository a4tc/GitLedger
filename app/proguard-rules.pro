# Enum names are persisted in Room and backup JSON and parsed via valueOf().
-keepclassmembers enum com.gitledger.app.domain.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
