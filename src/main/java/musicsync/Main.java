package musicsync;

import javafx.application.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import atlantafx.base.theme.*;
import java.nio.file.*;
import java.util.*;
import java.util.prefs.Preferences;
import java.util.function.*;

public class Main extends Application {
    final Preferences prefs = Preferences.userNodeForPackage(Main.class);
    final TextField source = new TextField(), dest = new TextField(), extensions = new TextField("mp3,flac,jpg");
    final CheckBox deep = new CheckBox("SHA-256"), dark = new CheckBox("Sombre"),
            flat = new CheckBox("Navigation par dossier");
    final TreeView<Engine.Entry> left = new TreeView<>(), right = new TreeView<>();
    final Label info = new Label("Choisir les dossiers puis analyser"), location = new Label();
    final ProgressBar progress = new ProgressBar(0);
    final Set<Path> selected = new HashSet<>();
    final Button analyze = new Button("Analyser"), sync = new Button("Synchroniser →"),
            delete = new Button("Supprimer sur USB"), cancel = new Button("Annuler"), up = new Button("Dossier parent");
    Engine.Scan scan;
    Path a, b, folder = Path.of("");
    Task<?> running;
    volatile boolean stop;
    Stage stage;
    VBox controls;
    boolean rendering;

    public static void main(String[] args) {
        launch(args);
    }

    public void start(Stage s) {
        stage = s;
        source.setText(prefs.get("source", ""));
        dest.setText(prefs.get("dest", ""));
        extensions.setText(prefs.get("extensions", "mp3"));
        dark.setSelected(prefs.getBoolean("dark", false));
        theme();
        dark.setOnAction(e -> {
            theme();
            save();
        });
        flat.setOnAction(e -> {
            folder = Path.of("");
            render();
        });
        up.setOnAction(e -> {
            folder = folder.getParent() == null ? Path.of("") : folder.getParent();
            render();
        });
        analyze.setOnAction(e -> analyze());
        sync.setOnAction(e -> sync());
        delete.setOnAction(e -> remove());
        cancel.setOnAction(e -> {
            if (running != null) {
                stop = true;
                info.setText("Annulation demandée…");
            }
        });
        left.setCellFactory(v -> cell(true));
        right.setCellFactory(v -> cell(false));
        for (var tree : List.of(left, right)) {
            tree.setShowRoot(false);
            tree.setOnMouseClicked(e -> {
                if (flat.isSelected() && e.getClickCount() == 2) {
                    var t = tree.getSelectionModel().getSelectedItem();
                    if (t != null && t.getValue().directory()) {
                        folder = t.getValue().relative();
                        render();
                    }
                }
            });
        }
        var split = new SplitPane(new VBox(6, new Label("Bibliothèque locale"), left),
                new VBox(6, new Label("Clé USB / destination"), right));
        split.setDividerPositions(.5);
        VBox.setVgrow(left, Priority.ALWAYS);
        VBox.setVgrow(right, Priority.ALWAYS);
        controls = new VBox(8, pathRow("Source", source), pathRow("Destination", dest),
                new HBox(10, new Label("Extensions (* = tout)"), extensions, deep, dark),
                new HBox(10, analyze, flat, up, location));
        var root = new VBox(10, controls, split, new HBox(10, sync, delete, cancel), progress, info);
        root.setPadding(new Insets(14));
        VBox.setVgrow(split, Priority.ALWAYS);
        progress.setMaxWidth(Double.MAX_VALUE);
        s.setScene(new Scene(root, 1100, 700));
        s.setTitle("MusicSync USB 0.1 — Java");
        s.show();
        busy(false);
    }

    void theme() {
        Application.setUserAgentStylesheet(dark.isSelected() ? new PrimerDark().getUserAgentStylesheet()
                : new PrimerLight().getUserAgentStylesheet());
    }

    void save() {
        prefs.put("source", source.getText());
        prefs.put("dest", dest.getText());
        prefs.put("extensions", extensions.getText());
        prefs.putBoolean("dark", dark.isSelected());
    }

    HBox pathRow(String label, TextField field) {
        var button = new Button("Parcourir…");
        button.setOnAction(e -> {
            var chooser = new DirectoryChooser();
            var f = chooser.showDialog(stage);
            if (f != null)
                field.setText(f.getAbsolutePath());
        });
        HBox.setHgrow(field, Priority.ALWAYS);
        return new HBox(8, new Label(label), field, button);
    }

    void busy(boolean v) {
        controls.setDisable(v);
        left.setDisable(v);
        right.setDisable(v);
        sync.setDisable(v || scan == null);
        delete.setDisable(v || scan == null);
        cancel.setDisable(!v);
    }

    void error(Throwable e) {
        info.setText("Erreur : " + e.getMessage());
        new Alert(Alert.AlertType.ERROR, e.toString()).showAndWait();
    }

    <T> void run(Task<T> t, Consumer<T> success) {
        stop = false;
        running = t;
        busy(true);
        progress.progressProperty().bind(t.progressProperty());
        t.setOnSucceeded(e -> {
            finish();
            success.accept(t.getValue());
        });
        t.setOnFailed(e -> {
            finish();
            scan = null;
            render();
            busy(false);
            error(t.getException());
        });
        t.setOnCancelled(e -> {
            finish();
            scan = null;
            render();
            busy(false);
            info.setText("Annulé — relancer l’analyse après arrêt du transfert.");
        });
        Thread th = new Thread(t, "musicsync-worker");
        th.setDaemon(true);
        th.start();
    }

    void finish() {
        progress.progressProperty().unbind();
        progress.setProgress(0);
        running = null;
        busy(false);
    }

    void analyze() {
        try {
            if (source.getText().isBlank() || dest.getText().isBlank())
                throw new IllegalArgumentException("Choisir deux dossiers");
            a = Path.of(source.getText()).toRealPath();
            b = Path.of(dest.getText()).toRealPath();
            save();
            Set<String> ext = new HashSet<>();
            for (String x : extensions.getText().split("[,; ]+"))
                if (!x.isBlank())
                    ext.add(x.toLowerCase(Locale.ROOT).replaceFirst("^\\.", ""));
            if (ext.isEmpty())
                throw new IllegalArgumentException("Extensions vides");
            boolean hash = deep.isSelected();
            scan = null;
            selected.clear();
            folder = Path.of("");
            render();
            info.setText("Analyse…");
            run(new Task<Engine.Scan>() {
                protected Engine.Scan call() throws Exception {
                    return Engine.scan(a, b, ext, hash, () -> stop);
                }
            }, v -> {
                scan = v;
                render();
                busy(false);
                summary();
            });
        } catch (Exception e) {
            error(e);
        }
    }

    boolean eligible(Path p) {
        return scan != null && scan.left().containsKey(p) && !scan.left().get(p).directory()
                && scan.status().get(p) != Engine.Status.SAME;
    }

    List<Path> targets(Path p) {
        return scan.left().keySet().stream().filter(q -> q.startsWith(p) && eligible(q)).toList();
    }

    TreeCell<Engine.Entry> cell(boolean src) {
        return new TreeCell<>() {
            protected void updateItem(Engine.Entry e, boolean empty) {
                super.updateItem(e, empty);
                setText(null);
                setGraphic(null);
                if (empty || e == null || scan == null)
                    return;
                var label = new Label((e.directory() ? "▸ " : "♫ ") + e.relative().getFileName());
                if (src) {
                    var st = scan.status().get(e.relative());
                    label.setStyle("-fx-text-fill: " + (st == Engine.Status.SAME ? "#25965b"
                            : st == Engine.Status.ABSENT ? "#dc4545" : "#b88a00") + ";");
                    var cb = new CheckBox();
                    var paths = targets(e.relative());
                    long n = paths.stream().filter(selected::contains).count();
                    cb.setDisable(paths.isEmpty());
                    cb.setSelected(n > 0 && n == paths.size());
                    cb.setIndeterminate(n > 0 && n < paths.size());
                    cb.setOnAction(x -> {
                        if (n == paths.size())
                            selected.removeAll(paths);
                        else
                            selected.addAll(paths);
                        left.refresh();
                        summary();
                    });
                    setGraphic(new HBox(6, cb, label));
                } else
                    setGraphic(label);
            }
        };
    }

    void render() {
        location.setText(folder.toString());
        for (boolean src : new boolean[] { true, false }) {
            var tree = src ? left : right;
            var root = new TreeItem<Engine.Entry>();
            root.setExpanded(true);
            if (scan != null) {
                var map = src ? scan.left() : scan.right();
                var nodes = new HashMap<Path, TreeItem<Engine.Entry>>();
                var entries = new ArrayList<>(map.values());
                entries.sort(Comparator.comparingInt((Engine.Entry e) -> e.relative().getNameCount())
                        .thenComparing(e -> e.relative().toString(), String.CASE_INSENSITIVE_ORDER));
                for (var e : entries) {
                    Path p = e.relative().getParent();
                    if (flat.isSelected() && !Objects.equals(p, folder.toString().isEmpty() ? null : folder))
                        continue;
                    var item = new TreeItem<>(e);
                    nodes.put(e.relative(), item);
                    var parent = flat.isSelected() ? root : nodes.getOrDefault(p, root);
                    parent.getChildren().add(item);
                }
            }
            tree.setRoot(root);
        }
    }

    void summary() {
        if (scan == null)
            return;
        long bytes = selected.stream().mapToLong(p -> scan.left().get(p).size()).sum();
        try {
            info.setText(String.format("%d fichiers sélectionnés · %.1f Mo à copier · %.2f Go libres", selected.size(),
                    bytes / 1e6, Files.getFileStore(b).getUsableSpace() / 1e9));
        } catch (Exception e) {
            info.setText(e.toString());
        }
    }

    boolean confirm(String msg) {
        return new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.OK, ButtonType.CANCEL).showAndWait()
                .orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    void sync() {
        if (scan == null || selected.isEmpty())
            return;
        var list = List.copyOf(selected);
        long replacements = list.stream().filter(scan.right()::containsKey).count();
        if (!confirm("Copier " + list.size() + " fichiers, dont " + replacements + " remplacements ?"))
            return;
        Path src = a, dst = b;
        run(new Task<Void>() {
            protected Void call() throws Exception {
                int i = 0;
                for (Path p : list) {
                    Engine.copy(src, dst, p, () -> stop);
                    updateProgress(++i, list.size());
                }
                return null;
            }
        }, v -> analyze());
    }

    void remove() {
        if (scan == null)
            return;
        var item = right.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        Path p = item.getValue().relative();
        if (!confirm("Supprimer définitivement sur la destination : " + p
                + " ? Tous les fichiers du dossier seront supprimés, même hors filtre."))
            return;
        Path src = a, dst = b;
        run(new Task<Void>() {
            protected Void call() throws Exception {
                Engine.delete(src, dst, p);
                return null;
            }
        }, v -> analyze());
    }
}
