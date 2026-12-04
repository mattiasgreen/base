package app;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import nu.validator.messages.MessageEmitterAdapter;
import nu.validator.servlet.imagereview.ImageCollector;
import nu.validator.source.SourceCode;
import nu.validator.validation.SimpleDocumentValidator;
import org.junit.jupiter.api.Test;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;

/**
 * Fast Ring 1 static contract tests for Vanilla ES6 purity, HTML validity, DOM IDs, CSS variables,
 * and Markdown documentation links.
 */
class ContractRulesTest {

    private static final List<String> FORBIDDEN_JS_CORE_TOKENS =
            List.of("window.", "document.", "localStorage", "sessionStorage", "fetch(", "Date.now(");
    private static final List<String> FORBIDDEN_JS_SHELL_TOKENS =
            List.of("window.alert(", "window.confirm(", "alert(", "confirm(");

    private static final Pattern CSS_DECL = Pattern.compile("(--[a-zA-Z0-9_-]+)\\s*:");
    private static final Pattern CSS_VAR_REF = Pattern.compile("var\\(\\s*(--[a-zA-Z0-9_-]+)");
    private static final Pattern HTML_ID = Pattern.compile("id=\"([^\"]+)\"");
    private static final Pattern DOM_IDS_ENTRY = Pattern.compile(":\\s*'([a-z0-9-]+)'");

    @Test
    void webCoreModulesRemainPureAndNeverImportShell() throws IOException {
        Path webCore = Path.of("web/core");
        List<String> violations = new ArrayList<>();
        for (Path jsFile : filesWithExtension(webCore, ".js")) {
            String raw = Files.readString(jsFile, StandardCharsets.UTF_8);
            String code = raw.replaceAll("/\\*[\\s\\S]*?\\*/", "").replaceAll("//.*", "");
            for (String token : FORBIDDEN_JS_CORE_TOKENS) {
                if (code.contains(token)) {
                    violations.add(jsFile + " contains forbidden browser global/IO token: " + token);
                }
            }
            if (code.contains("../shell/") || code.contains("./shell/")) {
                violations.add(jsFile + " imports from web/shell/");
            }
        }
        assertTrue(violations.isEmpty(), "JS core purity violations:\n" + String.join("\n", violations));
    }

    @Test
    void webJsNeverUsesBlockingAlertOrConfirm() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Path jsFile : filesWithExtension(Path.of("web"), ".js")) {
            String content = Files.readString(jsFile, StandardCharsets.UTF_8);
            for (String token : FORBIDDEN_JS_SHELL_TOKENS) {
                if (content.contains(token)) {
                    violations.add(jsFile + " uses forbidden blocking dialog: " + token);
                }
            }
        }
        assertTrue(violations.isEmpty(), "JS blocking dialog violations:\n" + String.join("\n", violations));
    }

    @Test
    void cssVariablesAllResolveToDeclaredCustomProperties() throws IOException {
        Set<String> declared = new HashSet<>();
        List<String> violations = new ArrayList<>();
        List<Path> cssFiles = filesWithExtension(Path.of("web"), ".css");
        for (Path css : cssFiles) {
            String content = Files.readString(css, StandardCharsets.UTF_8);
            Matcher m = CSS_DECL.matcher(content);
            while (m.find()) {
                declared.add(m.group(1));
            }
        }
        for (Path css : cssFiles) {
            String content = Files.readString(css, StandardCharsets.UTF_8);
            Matcher m = CSS_VAR_REF.matcher(content);
            while (m.find()) {
                if (!declared.contains(m.group(1))) {
                    violations.add(css + " references undefined CSS variable " + m.group(1));
                }
            }
        }
        assertTrue(violations.isEmpty(), "CSS variable violations:\n" + String.join("\n", violations));
    }

    @Test
    void domIdContractsMatchIndexHtml() throws IOException {
        String html = Files.readString(Path.of("web/index.html"), StandardCharsets.UTF_8);
        Set<String> htmlIds = new HashSet<>();
        Matcher idMatcher = HTML_ID.matcher(html);
        while (idMatcher.find()) {
            htmlIds.add(idMatcher.group(1));
        }
        String domJs = Files.readString(Path.of("web/shell/dom.js"), StandardCharsets.UTF_8);
        List<String> missing = new ArrayList<>();
        Matcher refMatcher = DOM_IDS_ENTRY.matcher(domJs);
        while (refMatcher.find()) {
            String id = refMatcher.group(1);
            if (!htmlIds.contains(id)) {
                missing.add("DOM_IDS references missing HTML id='" + id + "'");
            }
        }
        assertTrue(missing.isEmpty(), "DOM ID contract violations:\n" + String.join("\n", missing));
    }

    @Test
    void htmlPassesW3cNuValidator() throws Exception {
        List<String> errors = new ArrayList<>();
        SimpleDocumentValidator validator = new SimpleDocumentValidator();
        validator.setUpMainSchema("http://s.validator.nu/html5-rdfalite.rnc", new ErrorHandler() {
            @Override
            public void warning(SAXParseException e) {}

            @Override
            public void error(SAXParseException e) {
                errors.add("Schema error: " + e.getMessage());
            }

            @Override
            public void fatalError(SAXParseException e) {
                errors.add("Schema fatal: " + e.getMessage());
            }
        });
        validator.setUpValidatorAndParsers(
                new ErrorHandler() {
                    @Override
                    public void warning(SAXParseException e) {}

                    @Override
                    public void error(SAXParseException e) {
                        errors.add("HTML error L" + e.getLineNumber() + ": " + e.getMessage());
                    }

                    @Override
                    public void fatalError(SAXParseException e) {
                        errors.add("HTML fatal L" + e.getLineNumber() + ": " + e.getMessage());
                    }
                },
                true,
                false);
        byte[] bytes = Files.readAllBytes(Path.of("web/index.html"));
        InputSource source = new InputSource(new ByteArrayInputStream(bytes));
        source.setSystemId("web/index.html");
        validator.checkHtmlInputSource(source);
        // Keep references to unused imports away
        assertTrue(MessageEmitterAdapter.class != null && ImageCollector.class != null && SourceCode.class != null);
        assertTrue(errors.isEmpty(), "W3C Nu HTML validation errors:\n" + String.join("\n", errors));
    }

    private static List<Path> filesWithExtension(Path dir, String ext) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(ext))
                    .sorted()
                    .toList();
        }
    }
}
