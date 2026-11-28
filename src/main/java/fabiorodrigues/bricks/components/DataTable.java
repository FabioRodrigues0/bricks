package fabiorodrigues.bricks.components;

import fabiorodrigues.bricks.core.Component;
import fabiorodrigues.bricks.core.StateList;
import fabiorodrigues.bricks.style.Modifier;
import javafx.scene.Node;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tabela de dados com suporte a pesquisa, ordenação, paginação, seleção de linhas
 * e ações por linha e por toolbar.
 *
 * <p>Gere o seu próprio estado interno — não usa {@code BricksApplication.state()}.
 * O re-render parcial (header + linhas + footer) acontece dentro do próprio componente,
 * sem desencadear um re-render de toda a aplicação.</p>
 *
 * <pre>{@code
 * new DataTable<Aluno>()
 *     .items(alunos)
 *     .searchable()
 *     .columnToggle()
 *     .toolbarAction("Exportar", () -> exportar())
 *     .toolbarAction("Apagar selecionados",
 *         () -> apagar(tabela.getSelected()),
 *         SelectionMode.REQUIRES_SELECTION)
 *     .column("Nome", Aluno::nome).bold()
 *     .column("Turma", Aluno::turma).width(80).align(Align.CENTER)
 *     .actionColumn(new TableAction<Aluno>()
 *         .icon("fas-pencil").tooltip("Editar").onClick(a -> editar(a)))
 *     .actionColumn(new TableAction<Aluno>()
 *         .icon("fas-trash").tooltip("Apagar").danger().onClick(a -> apagar(a)))
 *     .selectable()
 * }</pre>
 *
 * @param <T> o tipo dos itens da tabela
 */
public class DataTable<T> implements Component {

    /**
     * Estratégia de pesquisa fornecida pelo utilizador, para substituir a pesquisa
     * por substring embutida (ex.: ligar um algoritmo de busca próprio).
     *
     * @param <T> o tipo dos itens da tabela
     */
    @FunctionalInterface
    public interface TableSearch<T> {
        /**
         * Localiza as linhas que correspondem à pesquisa.
         *
         * @param rows  linhas candidatas, na ordem atual da tabela
         * @param query texto introduzido no campo de pesquisa (nunca vazio)
         * @return índices (em {@code rows}) das linhas correspondentes; vazio se nenhuma
         */
        List<Integer> find(List<T> rows, String query);
    }

    /**
     * Estratégia de ordenação fornecida pelo utilizador, para substituir o
     * {@code List.sort} embutido (ex.: ligar um algoritmo de ordenação próprio).
     *
     * @param <T> o tipo dos itens da tabela
     */
    @FunctionalInterface
    public interface TableSort<T> {
        /**
         * Ordena as linhas segundo o comparador dado.
         *
         * <p>O comparador já reflete a coluna ativa e o sentido asc/desc — o
         * algoritmo deve limitar-se a reordenar usando {@code cmp.compare(a, b)}.</p>
         *
         * @param rows linhas a ordenar
         * @param cmp  comparador de duas linhas (negativo = {@code a} antes de {@code b})
         * @return nova lista ordenada (pode ser a mesma instância se ordenada in-place)
         */
        List<T> sort(List<T> rows, Comparator<T> cmp);
    }

    // ── estado partilhado com os subcomponentes ───────────────────────────────────

    static class DataTableState<T> {
        List<T> items = new ArrayList<>();
        int pageSize = 20;
        String searchQuery = "";
        int currentPage = 0;
        DataTableColumn<T> sortColumn = null;
        boolean sortAscending = true;
        final Set<T> selectedItems = new HashSet<>();
        final Map<DataTableColumn<T>, Boolean> columnVisible = new LinkedHashMap<>();
        /** Botões da toolbar com REQUIRES_SELECTION, atualizados diretamente em cada refresh. */
        final List<javafx.scene.control.Button> selectionDependentBtns = new ArrayList<>();
        Runnable onRefresh;
        /** Pesquisa fornecida pelo utilizador; {@code null} usa a pesquisa por substring. */
        TableSearch<T> customSearch;
        /** Ordenação fornecida pelo utilizador; {@code null} usa {@code List.sort}. */
        TableSort<T> customSort;

        record ActionDef(String label, Runnable action, SelectionMode mode) {}

        List<T> getFilteredAndSorted() {
            List<T> result = new ArrayList<>(items);
            if (!searchQuery.isEmpty()) {
                result = customSearch != null
                        ? applyCustomSearch(result)
                        : applyDefaultSearch(result);
            }
            if (sortColumn != null) {
                Comparator<T> cmp = columnComparator();
                result = customSort != null
                        ? new ArrayList<>(customSort.sort(result, cmp))
                        : sortedWithDefault(result, cmp);
            }
            return result;
        }

        /** Filtra pela pesquisa do utilizador, mapeando os índices devolvidos para linhas. */
        private List<T> applyCustomSearch(List<T> rows) {
            List<Integer> indices = customSearch.find(rows, searchQuery);
            if (indices == null || indices.isEmpty()) return new ArrayList<>();
            List<T> matched = new ArrayList<>(indices.size());
            for (int i : indices) {
                if (i >= 0 && i < rows.size()) matched.add(rows.get(i));
            }
            return matched;
        }

        /** Pesquisa por substring (ignora maiúsculas) sobre as colunas visíveis. */
        private List<T> applyDefaultSearch(List<T> rows) {
            String query = searchQuery.toLowerCase();
            return rows.stream()
                    .filter(item -> columnVisible.entrySet().stream()
                            .filter(Map.Entry::getValue)
                            .map(Map.Entry::getKey)
                            .anyMatch(col -> {
                                try {
                                    String val = col.getValueFunction().apply(item);
                                    return val != null && val.toLowerCase().contains(query);
                                } catch (Exception e) {
                                    return false;
                                }
                            }))
                    .collect(Collectors.toList());
        }

        /** Comparador de linhas pela coluna ativa, já com o sentido asc/desc aplicado. */
        private Comparator<T> columnComparator() {
            final boolean asc = sortAscending;
            final DataTableColumn<T> col = sortColumn;
            return (a, b) -> {
                String va = col.getValueFunction().apply(a);
                String vb = col.getValueFunction().apply(b);
                if (va == null) va = "";
                if (vb == null) vb = "";
                int c = va.compareToIgnoreCase(vb);
                return asc ? c : -c;
            };
        }

        private List<T> sortedWithDefault(List<T> rows, Comparator<T> cmp) {
            rows.sort(cmp);
            return rows;
        }

        List<T> getPageItems(List<T> all) {
            int from = currentPage * pageSize;
            if (from >= all.size()) return Collections.emptyList();
            return all.subList(from, Math.min(from + pageSize, all.size()));
        }

        int totalPages(List<T> all) {
            return Math.max(1, (int) Math.ceil((double) all.size() / pageSize));
        }
    }

    // ── configuração ─────────────────────────────────────────────────────────────

    private List<T> items = new ArrayList<>();
    private boolean searchable = false;
    private boolean columnToggle = false;
    private boolean selectable = false;
    private final List<DataTableColumn<T>> columns = new ArrayList<>();
    private final List<TableAction<T>> tableActions = new ArrayList<>();
    private final List<DataTableState.ActionDef> toolbarActionDefs = new ArrayList<>();
    private int pageSize = 20;
    private DataTableColumn<T> lastColumn;
    private Modifier modifier;
    private TableSearch<T> customSearch;
    private TableSort<T> customSort;

    // Estado persistente — sobrevive a re-renders da app, mantém seleção e página atual
    private final DataTableState<T> state = new DataTableState<>();

    // ── métodos builder ───────────────────────────────────────────────────────────

    /**
     * Define a fonte de dados como {@code List} estática.
     *
     * @param items lista de itens
     * @return este componente para encadeamento
     */
    public DataTable<T> items(List<T> items) {
        this.items = new ArrayList<>(items);
        return this;
    }

    /**
     * Define a fonte de dados como {@link StateList} reativa.
     *
     * @param items lista reativa de itens
     * @return este componente para encadeamento
     */
    public DataTable<T> items(StateList<T> items) {
        this.items = new ArrayList<>(items.get());
        return this;
    }

    /** Ativa o campo de pesquisa na toolbar com a pesquisa por substring embutida. */
    public DataTable<T> searchable() {
        this.searchable = true;
        return this;
    }

    /**
     * Ativa o campo de pesquisa na toolbar usando uma estratégia própria.
     *
     * <p>A {@code search} recebe as linhas na ordem atual e o texto pesquisado e
     * devolve os índices das linhas correspondentes — permite ligar um algoritmo
     * de busca próprio em vez do {@code String.contains} embutido.</p>
     *
     * @param search estratégia de pesquisa
     * @return este componente para encadeamento
     */
    public DataTable<T> searchable(TableSearch<T> search) {
        this.searchable = true;
        this.customSearch = search;
        return this;
    }

    /**
     * Define uma estratégia de ordenação própria, usada ao ordenar por uma coluna.
     *
     * <p>Substitui o {@code List.sort} embutido — permite ligar um algoritmo de
     * ordenação próprio. O comparador recebido já reflete a coluna ativa e o
     * sentido ascendente/descendente.</p>
     *
     * @param sort estratégia de ordenação
     * @return este componente para encadeamento
     */
    public DataTable<T> sortWith(TableSort<T> sort) {
        this.customSort = sort;
        return this;
    }

    /** Ativa o botão de toggle de colunas na toolbar. */
    public DataTable<T> columnToggle() {
        this.columnToggle = true;
        return this;
    }

    /** Ativa a seleção de linhas com checkbox e clique na linha. */
    public DataTable<T> selectable() {
        this.selectable = true;
        return this;
    }

    /**
     * Adiciona uma coluna de dados. Os métodos {@link #bold()}, {@link #width(double)},
     * {@link #align(Align)} e {@link #wrapText()} seguintes aplicam-se a esta coluna.
     *
     * @param name          cabeçalho da coluna
     * @param valueFunction função que extrai o valor a apresentar
     * @return este componente para encadeamento
     */
    public DataTable<T> column(String name, Function<T, String> valueFunction) {
        lastColumn = new DataTableColumn<>(name, valueFunction);
        columns.add(lastColumn);
        return this;
    }

    /**
     * Adiciona uma coluna com configuracao inline via lambda.
     *
     * <pre>{@code
     * .column("Nome", Aluno::getNome, col -> col.width(250).bold().wrapText())
     * }</pre>
     *
     * @param name          cabecalho da coluna
     * @param valueFunction funcao que extrai o valor como String
     * @param config        lambda de configuracao da coluna
     * @return este componente para encadeamento
     */
    public DataTable<T> column(String name, Function<T, String> valueFunction,
                               Consumer<DataTableColumn<T>> config) {
        lastColumn = new DataTableColumn<>(name, valueFunction);
        columns.add(lastColumn);
        if (config != null) config.accept(lastColumn);
        return this;
    }

    /** Aplica negrito à última coluna adicionada. */
    public DataTable<T> bold() {
        if (lastColumn != null) lastColumn.setBold(true);
        return this;
    }

    /**
     * Define a largura fixa (px) da última coluna adicionada.
     *
     * @param w largura em pixels
     * @return este componente para encadeamento
     */
    public DataTable<T> width(double w) {
        if (lastColumn != null) lastColumn.setWidth(w);
        return this;
    }

    /**
     * Define o alinhamento da última coluna adicionada.
     *
     * @param align {@link Align#LEFT}, {@link Align#CENTER} ou {@link Align#RIGHT}
     * @return este componente para encadeamento
     */
    public DataTable<T> align(Align align) {
        if (lastColumn != null) lastColumn.setAlign(align);
        return this;
    }

    /** Ativa o word wrap na última coluna adicionada. */
    public DataTable<T> wrapText() {
        if (lastColumn != null) lastColumn.setWrapText(true);
        return this;
    }

    /**
     * Adiciona uma coluna de ação — botão compacto 32×32 com ícone, por linha.
     *
     * @param action definição da ação
     * @return este componente para encadeamento
     */
    public DataTable<T> actionColumn(TableAction<T> action) {
        tableActions.add(action);
        return this;
    }

    /**
     * Adiciona um botão à toolbar, sempre ativo.
     *
     * @param label  texto do botão
     * @param action ação a executar
     * @return este componente para encadeamento
     */
    public DataTable<T> toolbarAction(String label, Runnable action) {
        toolbarActionDefs.add(new DataTableState.ActionDef(label, action, SelectionMode.ALWAYS));
        return this;
    }

    /**
     * Adiciona um botão à toolbar com controlo de disponibilidade.
     *
     * @param label  texto do botão
     * @param action ação a executar
     * @param mode   {@link SelectionMode#ALWAYS} ou {@link SelectionMode#REQUIRES_SELECTION}
     * @return este componente para encadeamento
     */
    public DataTable<T> toolbarAction(String label, Runnable action, SelectionMode mode) {
        toolbarActionDefs.add(new DataTableState.ActionDef(label, action, mode));
        return this;
    }

    /**
     * Define o número de itens por página (por defeito: 20).
     *
     * @param size número de itens por página
     * @return este componente para encadeamento
     */
    public DataTable<T> pageSize(int size) {
        this.pageSize = size;
        return this;
    }

    /**
     * Aplica um {@link Modifier} ao contentor raiz.
     *
     * @param modifier o modifier a aplicar
     * @return este componente para encadeamento
     */
    public DataTable<T> modifier(Modifier modifier) {
        this.modifier = modifier;
        return this;
    }

    /**
     * Devolve os itens atualmente selecionados.
     *
     * @return conjunto imutável de itens selecionados
     */
    public Set<T> getSelected() {
        return Collections.unmodifiableSet(state.selectedItems);
    }

    /**
     * Indica se a tabela está atualmente ordenada por alguma coluna.
     *
     * <p>Útil para condicionar uma pesquisa que exige dados ordenados (ex.: busca
     * binária): só a permitir quando {@code true} e sobre {@link #getSortColumnName()}.</p>
     *
     * @return {@code true} se houver coluna de ordenação ativa
     */
    public boolean isSorted() {
        return state.sortColumn != null;
    }

    /**
     * Devolve o nome da coluna pela qual a tabela está ordenada.
     *
     * @return nome da coluna de ordenação, ou {@code null} se não estiver ordenada
     */
    public String getSortColumnName() {
        return state.sortColumn != null ? state.sortColumn.getName() : null;
    }

    /**
     * Indica se a ordenação ativa é ascendente.
     *
     * @return {@code true} se ascendente (ou se não houver ordenação ativa)
     */
    public boolean isSortAscending() {
        return state.sortAscending;
    }

    // ── render — só orquestra subcomponentes ──────────────────────────────────────

    @Override
    public Node render() {
        // Atualiza o estado persistente com a configuração atual
        state.items = this.items;
        state.pageSize = this.pageSize;
        state.customSearch = this.customSearch;
        state.customSort = this.customSort;
        for (DataTableColumn<T> col : columns) {
            state.columnVisible.putIfAbsent(col, true);
        }

        // Raiz via Bricks Column (cast a VBox para poder adicionar filhos diretamente)
        Column root = new Column();
        VBox rootNode = (VBox) root.render();
        rootNode.setMaxWidth(Double.MAX_VALUE);

        // Body — contentor com referência para refresh parcial (direto VBox necessário)
        VBox body = new VBox();
        VBox.setVgrow(body, Priority.ALWAYS);

        // Footer — contentor que é recriado em cada refresh
        VBox footerContainer = new VBox();

        // ── callback de refresh parcial (não re-renderiza a app inteira) ──────────
        state.onRefresh = () -> {
            // Valida página atual
            List<T> all = state.getFilteredAndSorted();
            if (state.currentPage >= state.totalPages(all)) {
                state.currentPage = 0;
            }

            // Reconstrói header + linhas
            body.getChildren().clear();
            body.getChildren().add(
                    new DataTableHeader<>(state, columns, selectable, tableActions).render()
            );
            body.getChildren().add(new Divider().render());
            body.getChildren().add(
                    new DataTableBody<>(state, columns, selectable, tableActions).render()
            );

            // Reconstrói footer (paginação muda a cada refresh)
            footerContainer.getChildren().clear();
            footerContainer.getChildren().add(
                    new DataTableFooter<>(state, pageSize).render()
            );

            // Atualiza botões da toolbar que dependem de seleção
            boolean hasSelection = !state.selectedItems.isEmpty();
            for (javafx.scene.control.Button btn : state.selectionDependentBtns) {
                btn.setDisable(!hasSelection);
            }
        };

        // ── toolbar (opcional, construída uma vez) ────────────────────────────────
        boolean needsToolbar = searchable || columnToggle || !toolbarActionDefs.isEmpty();
        if (needsToolbar) {
            state.selectionDependentBtns.clear();
            rootNode.getChildren().add(
                    new DataTableToolbar<>(state, searchable, columnToggle,
                            toolbarActionDefs, columns).render()
            );
            rootNode.getChildren().add(new Divider().render());
        }

        rootNode.getChildren().add(body);
        rootNode.getChildren().add(footerContainer);

        // Render inicial
        state.onRefresh.run();

        if (modifier != null) {
            modifier.applyTo(rootNode);
        }

        return rootNode;
    }
}
