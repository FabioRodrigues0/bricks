package fabiorodrigues.bricks.components;

import fabiorodrigues.bricks.core.BricksApplication;
import fabiorodrigues.bricks.core.Component;
import fabiorodrigues.bricks.style.BricksTheme;
import javafx.beans.InvalidationListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.WindowEvent;

/**
 * Janela modal bloqueante. Herda o tema da app principal.
 *
 * <p>O modal é uma janela transparente do tamanho da janela principal, colocada por cima
 * dela: um fundo escuro semitransparente ocupa tudo e o conteúdo aparece num cartão ao
 * centro. Assim o rato fica sempre sobre o modal enquanto estiver sobre a app, o que evita
 * que gestores de janelas com "foco segue o rato" (ex.: Hyprland) lhe tirem o foco.</p>
 *
 * <p>Fecha ao clicar no fundo escuro, com Esc, ao perder o foco (o rato/teclado foi para
 * outra aplicação) ou ao chamar {@code modal.close()}.</p>
 *
 * <pre>{@code
 * Modal.show(app, modal ->
 *     new Column().children(
 *         new Text("Titulo").fontSize(18),
 *         new Button("Fechar").onClick(() -> modal.close())
 *     )
 * );
 * }</pre>
 */
public class Modal {

    /**
     * Interface funcional que recebe o Stage do modal para permitir
     * fechar a janela de dentro do conteudo.
     */
    @FunctionalInterface
    public interface ModalContent {
        Component build(Stage modal);
    }

    private Modal() {}

    /**
     * Abre um modal com tamanho default (400x300) e sem titulo.
     *
     * @param app     a aplicacao Bricks atual
     * @param content lambda que recebe o Stage e devolve o Component a mostrar
     */
    public static void show(BricksApplication app, ModalContent content) {
        show(app, null, 400, 300, content);
    }

    /**
     * Abre um modal com titulo e tamanho default (400x300).
     *
     * @param app     a aplicacao Bricks atual
     * @param title   titulo da janela modal
     * @param content lambda que recebe o Stage e devolve o Component a mostrar
     */
    public static void show(BricksApplication app, String title, ModalContent content) {
        show(app, title, 400, 300, content);
    }

    /**
     * Abre um modal com titulo e tamanho custom.
     *
     * @param app     a aplicacao Bricks atual
     * @param title   titulo da janela modal (null para sem titulo)
     * @param width   largura da janela em pixels
     * @param height  altura da janela em pixels
     * @param content lambda que recebe o Stage e devolve o Component a mostrar
     */
    public static void show(BricksApplication app, String title,
                            double width, double height, ModalContent content) {
        show(app, title, width, height, true, content);
    }

    /**
     * Abre um modal sem a barra nativa da janela (minimizar, maximizar, fechar).
     *
     * @param app     a aplicacao Bricks atual
     * @param content lambda que recebe o Stage e devolve o Component a mostrar
     */
    public static void showUndecorated(BricksApplication app, ModalContent content) {
        showUndecorated(app, null, 400, 300, content);
    }

    /**
     * Abre um modal sem a barra nativa da janela (minimizar, maximizar, fechar).
     *
     * @param app     a aplicacao Bricks atual
     * @param title   titulo da janela modal (fica disponivel no Stage, mas nao aparece sem decoracao)
     * @param content lambda que recebe o Stage e devolve o Component a mostrar
     */
    public static void showUndecorated(BricksApplication app, String title, ModalContent content) {
        showUndecorated(app, title, 400, 300, content);
    }

    /**
     * Abre um modal sem a barra nativa da janela (minimizar, maximizar, fechar)
     * e com tamanho custom.
     *
     * @param app     a aplicacao Bricks atual
     * @param title   titulo da janela modal (fica disponivel no Stage, mas nao aparece sem decoracao)
     * @param width   largura da janela em pixels
     * @param height  altura da janela em pixels
     * @param content lambda que recebe o Stage e devolve o Component a mostrar
     */
    public static void showUndecorated(BricksApplication app, String title,
                                       double width, double height, ModalContent content) {
        show(app, title, width, height, false, content);
    }

    private static void show(BricksApplication app, String title,
                             double width, double height, boolean decorated, ModalContent content) {
        Stage owner = app.getStage();
        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.initOwner(owner);
        modal.initStyle(StageStyle.TRANSPARENT);

        if (title != null) {
            modal.setTitle(title);
        }

        // cartao com o conteudo (o "modal" visivel)
        StackPane body = new StackPane();
        Runnable renderContent = () -> {
            body.getChildren().clear();
            Node node = content.build(modal).render();
            body.getChildren().add(node != null ? node : new Pane());
        };
        renderContent.run();
        app.addRerenderListener(renderContent);
        modal.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> app.removeRerenderListener(renderContent));

        VBox card = new VBox(12);
        card.getStyleClass().add("bricks-modal");
        if (decorated && title != null) {
            Label header = new Label(title);
            header.getStyleClass().add("bricks-modal-title");
            header.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
            card.getChildren().add(header);
        }
        card.getChildren().add(body);
        card.setPadding(new javafx.geometry.Insets(16));
        card.setPrefSize(width, height);
        card.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        card.setStyle("-fx-background-color: " + toCss(BricksTheme.current().colorScheme().background())
            + "; -fx-background-radius: 8;"
            + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.35), 24, 0.2, 0, 4);");

        // fundo escuro que ocupa a janela toda; clicar nele fecha o modal
        Region backdrop = new Region();
        backdrop.setStyle("-fx-background-color: rgba(0, 0, 0, 0.45);");
        backdrop.setOnMouseClicked(event -> modal.close());

        StackPane root = new StackPane(backdrop, card);
        StackPane.setAlignment(card, Pos.CENTER);
        // o tema define fundo no .root: aqui tem de ser transparente
        root.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(root, Color.TRANSPARENT);
        if (owner.getScene() != null) {
            scene.getStylesheets().addAll(owner.getScene().getStylesheets());
        }
        scene.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                modal.close();
            }
        });

        // acompanhar a janela principal (posicao e tamanho)
        InvalidationListener follow = obs -> cover(modal, owner);
        owner.xProperty().addListener(follow);
        owner.yProperty().addListener(follow);
        owner.widthProperty().addListener(follow);
        owner.heightProperty().addListener(follow);
        modal.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> {
            owner.xProperty().removeListener(follow);
            owner.yProperty().removeListener(follow);
            owner.widthProperty().removeListener(follow);
            owner.heightProperty().removeListener(follow);
        });

        modal.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) modal.close();
        });

        modal.setScene(scene);
        modal.setResizable(false);
        cover(modal, owner);
        modal.show();
    }

    /** Coloca o modal exatamente por cima da janela principal. */
    private static void cover(Stage modal, Stage owner) {
        modal.setX(owner.getX());
        modal.setY(owner.getY());
        modal.setWidth(owner.getWidth());
        modal.setHeight(owner.getHeight());
    }

    private static String toCss(Color c) {
        return String.format(java.util.Locale.ROOT, "rgba(%d, %d, %d, %.3f)",
            (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
            (int) Math.round(c.getBlue() * 255), c.getOpacity());
    }
}
