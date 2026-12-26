package io.github.astralefae.openisle;

/** Включает журнал раньше служб и экранов, чтобы в него попали и ошибки запуска. */
public class App extends android.app.Application {
    @Override public void onCreate() { super.onCreate(); Journal.init(this); }
}
