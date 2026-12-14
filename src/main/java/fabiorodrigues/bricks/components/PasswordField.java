package fabiorodrigues.bricks.components;

import fabiorodrigues.bricks.core.Component;
import fabiorodrigues.bricks.core.State;
import fabiorodrigues.bricks.core.ValidatedState;
import fabiorodrigues.bricks.style.Modifier;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * Campo de password: o texto escrito aparece mascarado.
 * Partilha o estilo do {@link TextField}, mas e sempre de uma linha e so aceita texto.
 *
 * <pre>{@code
 * new PasswordField().label("Password:").placeholder("Escreve a tua password...");
 * }</pre>
 *
 * <p>Ligado a um state (com validacao, o erro aparece por baixo depois de o {@link Form} submeter):</p>
 * <pre>{@code
 * new PasswordField().label("Password:").bindTo(vm.password); // State<String> ou ValidatedState<String>
 * }</pre>
 *
 * <p>Com botao para mostrar/esconder a password:</p>
 * <pre>{@code
 * new PasswordField().label("Password:").revealable();
 * }</pre>
 *
 * <p>Para ler o valor atual usa {@link #getValue()}.</p>
 */
public class PasswordField implements Component {

    private String value = "";
    private String label = null;
    private String placeholder = "";
    private Modifier modifier;
    private Consumer<String> onChange;
    private Consumer<KeyEvent> onKeyPressed;
    private State<String> boundState;
    private ValidatedState<?> validatedState;
    private boolean autoFocus = false;
    private boolean revealable = false;
    private javafx.scene.control.PasswordField control;

    /**
     * Adiciona um label acima do campo, alinhado a esquerda.
     *
     * @param label o texto do label
     * @return este componente para encadeamento
     */
    public PasswordField label(String label) {
        this.label = label;
        return this;
    }

    /**
     * Define o valor inicial do campo.
     *
     * @param value o texto inicial
     * @return este componente para encadeamento
     */
    public PasswordField value(String value) {
        this.value = value != null ? value : "";
        return this;
    }

    /**
     * Define o texto de placeholder mostrado quando o campo esta vazio.
     *
     * @param placeholder o texto de sugestao
     * @return este componente para encadeamento
     */
    public PasswordField placeholder(String placeholder) {
        this.placeholder = placeholder;
        return this;
    }

    /**
     * Ativa o foco automatico neste campo quando e mostrado.
     *
     * @return este componente para encadeamento
     */
    public PasswordField autoFocus() {
        this.autoFocus = true;
        return this;
    }

    /**
     * Adiciona um botao com um olho dentro do campo, a direita, que mostra
     * ou esconde a password.
     *
     * @return este componente para encadeamento
     */
    public PasswordField revealable() {
        this.revealable = true;
        return this;
    }

    /**
     * Define um callback chamado quando uma tecla e pressionada no campo
     * (ex: submeter com Enter).
     *
     * @param callback funcao que recebe o KeyEvent da tecla pressionada
     * @return este componente para encadeamento
     */
    public PasswordField onKeyPressed(Consumer<KeyEvent> callback) {
        this.onKeyPressed = callback;
        return this;
    }

    /**
     * Liga este campo a um {@link State}. O campo usa o valor atual do state como valor inicial
     * e atualiza o state automaticamente quando o utilizador escreve.
     *
     * <p>Se o state for um {@link ValidatedState}, o campo mostra a mensagem de erro por baixo
     * depois de {@link ValidatedState#validate()} ser chamado (ex: ao submeter um {@link Form}).</p>
     *
     * @param state o state a ligar
     * @return este componente para encadeamento
     */
    public PasswordField bindTo(State<String> state) {
        this.boundState = state;
        this.validatedState = state instanceof ValidatedState<?> vs ? vs : null;
        return this;
    }

    /**
     * Devolve o {@link ValidatedState} ligado a este campo, se existir.
     * Usado pelo {@link Form} para registar a validacao automaticamente.
     *
     * @return o ValidatedState ligado, ou null
     */
    public ValidatedState<?> getValidatedState() {
        return validatedState;
    }

    /**
     * Define um callback chamado sempre que o texto muda.
     *
     * @param callback funcao que recebe o novo valor do campo
     * @return este componente para encadeamento
     */
    public PasswordField onChange(Consumer<String> callback) {
        this.onChange = callback;
        return this;
    }

    /**
     * Aplica um {@link Modifier} com propriedades visuais reutilizaveis.
     *
     * @param modifier o modifier a aplicar
     * @return este componente para encadeamento
     */
    public PasswordField modifier(Modifier modifier) {
        this.modifier = modifier;
        return this;
    }

    /**
     * Devolve o valor atual do campo.
     *
     * @return o texto atual, ou o valor inicial se ainda nao foi renderizado
     */
    public String getValue() {
        return control != null ? control.getText() : value;
    }

    @Override
    public Node render() {
        String initialValue = boundState != null && boundState.get() != null
            ? boundState.get()
            : value;

        String error = validatedState != null ? validatedState.getError() : null;

        control = new javafx.scene.control.PasswordField();
        control.setText(initialValue);
        configure(control, error);

        // Listeners so no campo da password: no modo revealable o texto e partilhado,
        // por isso disparam uma unica vez por alteracao
        if (boundState != null) {
            control.textProperty().addListener((obs, oldVal, newVal) -> boundState.setQuietly(newVal));
        }
        if (onChange != null) {
            control.textProperty().addListener((obs, oldVal, newVal) -> onChange.accept(newVal));
        }

        Region field = revealable ? buildRevealable(error) : control;

        if (autoFocus) {
            Platform.runLater(control::requestFocus);
        }

        if (label != null || error != null) {
            VBox container = new VBox(4);
            container.setFillWidth(true);
            if (label != null) {
                container.getChildren().add(new Text(label).styleClass("bricks-label").render());
            }
            container.getChildren().add(field);
            if (error != null) {
                container.getChildren().add(new Text(error).styleClass("bricks-field-error").render());
            }
            LayoutUtils.applyExpansionToWrapper(field, container);
            return container;
        }

        return field;
    }

    /** Estilo e comportamento comuns ao campo mascarado e ao campo visivel. */
    private void configure(javafx.scene.control.TextField f, String error) {
        f.setPromptText(placeholder);
        // Reutiliza o estilo do TextField (PasswordField ja tem a classe "text-field")
        f.getStyleClass().add("bricks-text-field");
        if (revealable) {
            // espaco a direita para o botao do olho
            f.setStyle("-fx-padding: 8 36 8 12;");
        }
        if (onKeyPressed != null) {
            f.setOnKeyPressed(e -> onKeyPressed.accept(e));
        }
        if (modifier != null) {
            modifier.applyTo(f);
        }
        if (error != null) {
            f.getStyleClass().add("bricks-field-error-border");
        }
    }

    private Region buildRevealable(String error) {
        javafx.scene.control.TextField plain = new javafx.scene.control.TextField();
        plain.textProperty().bindBidirectional(control.textProperty());
        configure(plain, error);
        plain.setVisible(false);

        FontIcon icon = new FontIcon("fas-eye");
        icon.setIconSize(14);
        javafx.scene.control.Button toggle = new javafx.scene.control.Button();
        toggle.setGraphic(icon);
        toggle.getStyleClass().add("bricks-icon-button");
        toggle.setStyle("-fx-padding: 4 6 4 6;");
        toggle.setFocusTraversable(false);
        toggle.setTooltip(new Tooltip("Mostrar password"));
        toggle.setOnAction(e -> {
            boolean show = !plain.isVisible();
            plain.setVisible(show);
            control.setVisible(!show);
            icon.setIconLiteral(show ? "fas-eye-slash" : "fas-eye");
            toggle.getTooltip().setText(show ? "Esconder password" : "Mostrar password");
            javafx.scene.control.TextField target = show ? plain : control;
            target.requestFocus();
            target.positionCaret(target.getText().length());
        });

        StackPane stack = new StackPane(control, plain, toggle);
        StackPane.setAlignment(toggle, Pos.CENTER_RIGHT);
        StackPane.setMargin(toggle, new javafx.geometry.Insets(0, 4, 0, 0));
        LayoutUtils.applyExpansionToWrapper(control, stack);
        return stack;
    }
}
