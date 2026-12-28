package com.mongzera.euclasedls.graphics;

import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

enum HelpPage {
    COMPONENTS("Component guide", "components.md"),
    SHORTCUTS("Keyboard shortcuts", "shortcuts.md"),
    ABOUT("About EuclaseDLS", "about.md");

    private final String title;
    private final String filename;

    HelpPage(String title, String filename) {
        this.title = title;
        this.filename = filename;
    }

    String load(Path directory) throws IOException {
        Path file = directory.resolve(filename);
        if (Files.exists(file)) return Files.readString(file);
        try (var stream = HelpPage.class.getResourceAsStream("/help/" + filename)) {
            if (stream == null) throw new IOException("Missing help page " + filename);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static String render(String markdown) {
        var document = Parser.builder().build().parse(markdown);
        return HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true).build().render(document);
    }

    void show(Component parent) {
        Path directory = Path.of(System.getProperty("user.home"), "EuclaseDLS", "help");
        Path file = directory.resolve(filename);
        try {
            while (true) {
                String markdown = load(directory);
                JEditorPane view = new JEditorPane("text/html", render(markdown));
                view.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
                view.setFont(UIManager.getFont("Label.font"));
                view.setMargin(new Insets(8, 16, 8, 16));
                view.setEditable(false);
                view.setCaretPosition(0);
                JScrollPane scroll = new JScrollPane(view);
                scroll.setPreferredSize(this == ABOUT ? new Dimension(430, 250) : new Dimension(580, 460));
                JPanel content = new JPanel(new BorderLayout(12, 0));
                content.add(scroll);
                if (this == ABOUT) {
                    Image logo = new ImageIcon(HelpPage.class.getResource("/EuclaseDLSLogo.png")).getImage();
                    content.add(new JLabel(new ImageIcon(logo.getScaledInstance(112, 112, Image.SCALE_SMOOTH))),
                            BorderLayout.WEST);
                }
                if (JOptionPane.showOptionDialog(parent, content, title, JOptionPane.DEFAULT_OPTION,
                        JOptionPane.PLAIN_MESSAGE, null, new String[]{"Edit Markdown...", "Close"}, "Close") != 0) return;

                JTextArea editor = new JTextArea(markdown, 22, 56);
                editor.setLineWrap(true);
                editor.setWrapStyleWord(true);
                editor.setCaretPosition(0);
                Object[] fields = {file.toString(), new JScrollPane(editor)};
                if (JOptionPane.showOptionDialog(parent, fields, "Edit " + filename, JOptionPane.DEFAULT_OPTION,
                        JOptionPane.PLAIN_MESSAGE, null, new String[]{"Save", "Cancel"}, "Save") == 0) {
                    Files.createDirectories(directory);
                    Files.writeString(file, editor.getText());
                }
            }
        } catch (IOException error) {
            JOptionPane.showMessageDialog(parent, error.getMessage(), title, JOptionPane.ERROR_MESSAGE);
        }
    }
}
