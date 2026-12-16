package fabiorodrigues.bricks.core;

import java.util.List;

/**
 * Classe base para scenes da aplicacao Bricks.
 * Permite separar a UI em ficheiros independentes em vez de ter tudo no root().
 *
 * <pre>{@code
 * public class LobbyScene extends BricksScene {
 *
 *     private final State<String> filtro = state("");
 *
 *     public LobbyScene(BricksApplication app) {
 *         super(app);
 *     }
 *
 *     @Override
 *     public Component render() {
 *         return new Column().children(
 *             new Button("Professor").onClick(() -> app.navigateTo(new ProfessorScene(app)))
 *         );
 *     }
 * }
 * }</pre>
 */
public abstract class BricksScene {

    protected final BricksApplication app;

    public BricksScene(BricksApplication app) {
        this.app = app;
    }

    /**
     * Cria um State LOCAL a esta scene, ligado ao re-render da app.
     * Quando o valor muda, a UI atualiza automaticamente.
     * Reset quando a scene e recriada.
     *
     * @param initial o valor inicial
     * @param <T>     o tipo do valor
     * @return o estado criado
     */
    protected <T> State<T> state(T initial) {
        State<T> s = new State<>(initial);
        s.addListener(() -> javafx.application.Platform.runLater(app::rerender));
        return s;
    }

    /**
     * Cria um {@link ValidatedState} LOCAL a esta scene, ligado ao re-render da app
     * (para os erros de validacao aparecerem quando o form e submetido).
     * Reset quando a scene e recriada.
     *
     * @param initial o valor inicial
     * @param <T>     o tipo do valor
     * @return o ValidatedState criado
     */
    protected <T> ValidatedState<T> validatedState(T initial) {
        ValidatedState<T> vs = new ValidatedState<>(initial);
        vs.addListener(() -> javafx.application.Platform.runLater(app::rerender));
        return vs;
    }

    /**
     * Cria um StateList LOCAL a esta scene, ligado ao re-render da app.
     * Reset quando a scene e recriada.
     *
     * @param initial lista com os valores iniciais
     * @param <T>     o tipo dos elementos
     * @return o StateList criado
     */
    protected <T> StateList<T> stateList(List<T> initial) {
        StateList<T> sl = new StateList<>(initial);
        sl.addListener(() -> javafx.application.Platform.runLater(app::rerender));
        return sl;
    }

    /**
     * Regista um ViewModel nesta scene, ligando-o ao ciclo de re-render da app.
     * Deve ser chamado no construtor da scene, antes de usar o ViewModel.
     *
     * <pre>{@code
     * public ProfessorScene(BricksApplication app, ProfessorViewModel vm) {
     *     super(app);
     *     use(vm);
     *     this.vm = vm;
     *     vm.carregarDisciplinas();
     * }
     * }</pre>
     *
     * @param vm o ViewModel a registar
     */
    protected void use(BricksViewModel vm) {
        vm.attach(app);
    }

    /**
     * Dispara o re-render da aplicacao.
     * Usar como callback do {@link fabiorodrigues.bricks.components.AppLayout#onToggle(Runnable)}.
     *
     * <pre>{@code
     * new AppLayout()
     *     .onToggle(this::rerender)
     *     .sidebar(...)
     * }</pre>
     */
    protected void rerender() {
        javafx.application.Platform.runLater(app::rerender);
    }

    /**
     * Cria um ScrollState para preservar a posicao do scroll de um LazyColumn
     * entre re-renders. Equivalente ao rememberScrollState() do Jetpack Compose.
     *
     * <pre>{@code
     * private final ScrollState scrollState = rememberScrollState();
     * }</pre>
     */
    protected ScrollState rememberScrollState() {
        return new ScrollState();
    }

    /**
     * Define a UI desta scene. Chamado pelo BricksApplication em cada re-render.
     *
     * @return o componente raiz da scene
     */
    public abstract Component render();
}
