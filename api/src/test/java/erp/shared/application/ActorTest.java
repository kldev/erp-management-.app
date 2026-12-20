package erp.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ActorTest {

    private static final Actor EWA = new Actor(new UUID(0, 1), Set.of());
    private static final Actor MAREK = new Actor(new UUID(0, 2), Set.of());

    @Test
    void isVisibleOnlyInsideTheScope() {
        assertThat(Actor.<Actor, RuntimeException>callAs(EWA, Actor::current)).isEqualTo(EWA);
        assertThatIllegalStateException().isThrownBy(Actor::current);
    }

    @Test
    void disappearsAfterAnException() {
        assertThatThrownBy(() ->
                        Actor.callAs(
                                EWA,
                                () -> {
                                    throw new IOException("broken");
                                }))
                .isInstanceOf(IOException.class);
        assertThatIllegalStateException().isThrownBy(Actor::current);
    }

    @Test
    void innerScopeDoesNotChangeTheOuterOne() {
        var seen =
                Actor.<Actor, RuntimeException>callAs(
                        EWA,
                        () -> {
                            Actor.<Actor, RuntimeException>callAs(MAREK, Actor::current);
                            return Actor.current();
                        });

        assertThat(seen).isEqualTo(EWA);
    }

    @Test
    void plainNewThreadDoesNotSeeIt() throws Exception {
        var error = new AtomicReference<Throwable>();

        Actor.callAs(
                EWA,
                () -> {
                    var thread = Thread.ofVirtual().unstarted(Actor::current);
                    thread.setUncaughtExceptionHandler((_, e) -> error.set(e));
                    thread.start();
                    thread.join();
                    return null;
                });

        assertThat(error.get()).isInstanceOf(IllegalStateException.class);
    }
}
