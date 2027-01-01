package com.dervarex.minified.utils.cli;

import java.io.PrintStream;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.apiguardian.api.API;

/**
 * Command line argument parser
 */
@API(status = API.Status.STABLE)
public class Parser {

    private static final Pattern NEGATIVE_NUMBER = Pattern.compile("-(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?"); // it works, don't touch it unless you know regex better than me

    private final Map<String, CommandHandler> commands = new LinkedHashMap<>();
    private final Map<String, String> aliases = new LinkedHashMap<>(); // alias with its prefix -> argument name
    private final Set<String> prefixes = new LinkedHashSet<>();
    private String program = "program";
    private String description = "";
    private PrintStream out;
    private PrintStream err;

    /**
     * Callback for an argument without values
     */
    @FunctionalInterface
    public interface NoArgCommand {
        void execute();
    }

    /**
     * Callback for an argument with two values
     */
    @FunctionalInterface
    public interface TwoArgCommand<T, U> {
        /**
         * Runs the command
         * @param arg1 the first value
         * @param arg2 the second value
         */
        void execute(T arg1, U arg2);
    }

    /**
     * Callback for an argument with three values
     */
    @FunctionalInterface
    public interface ThreeArgCommand<T, U, V> {
        /**
         * Runs the command
         * @param arg1 the first value
         * @param arg2 the second value
         * @param arg3 the third value
         */
        void execute(T arg1, U arg2, V arg3);
    }

    /**
     * More than three arguments.
     */
    @FunctionalInterface
    public interface VarArgsCommand {
        /**
         * Runs the command
         * @param args the values
         */
        void execute(String... args);
    }

    private static class CommandHandler {
        final Consumer<String[]> handler;
        final int paramCount;
        final String flag;
        final String helpText;

        CommandHandler(String arg, Consumer<String[]> handler, int paramCount, String helpText) {
            this.flag = arg;
            this.handler = handler;
            this.paramCount = paramCount;
            this.helpText = helpText;
        }
    }

    /**
     * Will use the default prefix "--"
     */
    public Parser() {
        this.prefixes.add("--");
    }

    /**
     * Constructor with custom prefixes
     * @param prefixes Prefixes that should be used. It's not recommended to use letters or numbers here, since that can mess with the parsing
     * @throws IllegalArgumentException if a prefix is null or empty
     */
    public Parser(String... prefixes) {
        if (prefixes.length == 0) {
            this.prefixes.add("--");
        } else {
            this.prefixes.addAll(checkPrefixes(prefixes));
        }
    }

    /**
     * Overwrites prefixes after creation of object, already registered arguments use the new ones too
     * @param prefixes updated prefixes list, the default prefix "--" is used if it's empty
     * @return parser object
     * @throws IllegalArgumentException if a prefix is null or empty
     */
    public Parser setPrefixes(String... prefixes) {
        List<String> updated = prefixes.length == 0 ? List.of("--") : checkPrefixes(prefixes);
        this.prefixes.clear();
        this.prefixes.addAll(updated);
        return this;
    }

    /**
     * Adds a prefix after creation of object, already registered arguments use it too
     * @param prefix prefix to be added
     * @return parser object
     * @throws IllegalArgumentException if a prefix is null or empty
     */
    public Parser addPrefix(String prefix) {
        this.prefixes.addAll(checkPrefixes(prefix));
        return this;
    }

    /**
     * Sets Description that will get shown in the help message.
     * @param description description to be shown
     * @return parser object
     */
    public Parser setDescription(String description) {
        this.description = description;
        return this;
    }

    /**
     * Sets Program "name". Will get shown in the help message.
     * This should be the command used to launch the program, so either the direct name if registered in the command line or the path to the executable.
     * @param program program name or path
     * @return parser object
     */
    public Parser setProgram(String program) {
        this.program = program;
        return this;
    }

    /**
     * Registers a cli argument
     * @param arg argument
     * @param helpText text to be shown in help
     * @param handler no-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, String helpText, NoArgCommand handler) {
        return addCommand(arg, helpText, 0, values -> handler.execute());
    }


    /**
     * Registers a cli argument
     * @param arg argument
     * @param helpText text to be shown in help
     * @param handler single-argument callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, String helpText, Consumer<String> handler) {
        return addCommand(arg, helpText, 1, values -> handler.accept(values[0]));
    }


    /**
     * Registers a cli argument
     * @param arg argument
     * @param helpText text to be shown in help
     * @param handler two-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, String helpText, TwoArgCommand<String, String> handler) {
        return addCommand(arg, helpText, 2, values -> handler.execute(values[0], values[1]));
    }


    /**
     * Registers a cli argument.
     * @param arg argument
     * @param helpText text to be shown in help
     * @param handler three-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, String helpText, ThreeArgCommand<String, String, String> handler) {
        return addCommand(arg, helpText, 3, values -> handler.execute(values[0], values[1], values[2]));
    }


    /**
     * Registers a cli argument
     * @param arg argument
     * @param helpText text to be shown in help
     * @param handler multi-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser registerVarArgs(String arg, String helpText, VarArgsCommand handler) {
        return addCommand(arg, helpText, -1, values -> handler.execute(values));
    }

    /**
     * Registers a cli argument
     * @param arg argument
     * @param handler no-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, NoArgCommand handler) {
        return register(arg, "", handler);
    }

    /**
     * Registers a cli argument
     * @param arg argument
     * @param handler single-argument callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, Consumer<String> handler) {
        return register(arg, "", handler);
    }

    /**
     * Registers a cli argument.
     * @param arg argument
     * @param handler two-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, TwoArgCommand<String, String> handler) {
        return register(arg, "", handler);
    }

    /**
     * Registers a cli argument.
     * @param arg argument
     * @param handler three-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser register(String arg, ThreeArgCommand<String, String, String> handler) {
        return register(arg, "", handler);
    }

    /**
     * Registers a cli argument.
     * @param arg argument
     * @param handler multi-arguments callback to be executed once triggered
     * @return parser object
     * @throws IllegalArgumentException if the name is null, empty or already registered
     */
    public Parser registerVarArgs(String arg, VarArgsCommand handler) {
        return registerVarArgs(arg, "", handler);
    }

    /**
     * Adds other ways to write an argument, like "-v" for "--version"
     * @param arg registered argument, or "help"
     * @param aliases aliases exactly as they should be typed, the prefixes of the parser don't matter here
     * @return parser object
     * @throws IllegalArgumentException if the argument isn't registered, or if an alias is already used, empty or starts with a letter or digit
     */
    @API(status = API.Status.EXPERIMENTAL)
    public Parser alias(String arg, String... aliases) {
        String name = arg == null ? "" : normalizeFlag(arg);
        CommandHandler command = findCommand(name);
        if (command == null && !name.equals("help")) {
            throw new IllegalArgumentException("Argument is not registered: " + arg);
        }
        for (String alias : aliases) {
            if (alias == null || alias.isEmpty() || Character.isLetterOrDigit(alias.charAt(0))) {
                throw new IllegalArgumentException("Alias must not be empty or start with a letter or digit: " + alias);
            }
            String used = extractFlag(alias);
            if (used != null && (used.equals("help") || findCommand(used) != null)) {
                throw new IllegalArgumentException("Alias is already used: " + alias);
            }
            this.aliases.put(alias, command == null ? name : command.flag);
        }
        return this;
    }

    private static List<String> checkPrefixes(String... prefixes) {
        for (String prefix : prefixes) {
            if (prefix == null || prefix.isEmpty()) {
                throw new IllegalArgumentException("Prefix must not be null or empty");
            }
        }
        return Arrays.asList(prefixes);
    }

    private Parser addCommand(String arg, String helpText, int paramCount, Consumer<String[]> handler) {
        String name = arg == null ? "" : normalizeFlag(arg);
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Argument name must not be null or empty: " + arg);
        }
        if (findCommand(name) != null) {
            throw new IllegalArgumentException("Argument is already registered: " + arg);
        }
        for (String prefix : prefixes) {
            if (aliases.containsKey(prefix + name)) {
                throw new IllegalArgumentException("Argument is already used as an alias: " + prefix + name);
            }
        }
        commands.put(name, new CommandHandler(name, handler, paramCount, helpText));
        return this;
    }

    private String matchingPrefix(String arg) {
        String best = null;
        for (String prefix : prefixes) {
            if (arg.startsWith(prefix) && (best == null || prefix.length() > best.length())) {
                best = prefix;
            }
        }
        return best;
    }

    // normalize flags (remove prefixes)
    private String normalizeFlag(String arg) {
        String prefix = matchingPrefix(arg);
        return prefix == null ? arg : arg.substring(prefix.length());
    }

    // check and extract flag names
    private String extractFlag(String arg) {
        int equals = arg.indexOf('=');
        if (aliases.containsKey(arg)) {
            return aliases.get(arg);
        }
        if (equals != -1 && aliases.containsKey(arg.substring(0, equals))) {
            return aliases.get(arg.substring(0, equals)) + arg.substring(equals);
        }
        String prefix = matchingPrefix(arg);
        return prefix == null ? null : arg.substring(prefix.length());
    }

    private CommandHandler findCommand(String flagName) {
        CommandHandler exact = commands.get(flagName);
        if (exact != null) {
            return exact;
        }
        for (CommandHandler command : commands.values()) {
            if (normalizeFlag(command.flag).equals(flagName)) {
                return command;
            }
        }
        return null;
    }

    private boolean isValue(String arg) {
        String flagName = extractFlag(arg);
        return flagName == null || (NEGATIVE_NUMBER.matcher(arg).matches() && findCommand(flagName) == null);
    }

    /**
     * Sets where the help message and the errors get printed to
     * @param out stream for the help message, null for System.out
     * @param err stream for the errors, null for System.err
     * @return parser object
     */
    @API(status = API.Status.EXPERIMENTAL)
    public Parser setOutput(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
        return this;
    }

    /**
     * Prints the generated help message
     */
    @API(status = API.Status.EXPERIMENTAL)
    public void printHelp() {
        PrintStream out = this.out == null ? System.out : this.out;
        out.println("Usage: " + program + " [options]");
        if (!description.isEmpty()) {
            out.println(description);
        }
        out.println();
        out.println("Options:");

        List<List<String>> flagColumns = new ArrayList<>();
        List<String> helpTexts = new ArrayList<>();

        // help arg
        if (findCommand("help") == null) {
            flagColumns.add(flagColumns("help", "help", 0));
            helpTexts.add("Show this help message");
        }

        // all registered commands
        for (CommandHandler cmd : commands.values()) {
            flagColumns.add(flagColumns(cmd.flag, normalizeFlag(cmd.flag), cmd.paramCount));
            String helpText = cmd.helpText.isEmpty() ? "No description" : cmd.helpText;
            String argDesc = getArgDescription(cmd.paramCount);
            helpTexts.add(argDesc.isEmpty() ? helpText : helpText + " " + argDesc);
        }

        // calculate width
        int[] widths = new int[flagColumns.get(0).size()];
        for (List<String> columns : flagColumns) {
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(widths[i], columns.get(i).length());
            }
        }

        // print
        for (int row = 0; row < flagColumns.size(); row++) {
            StringBuilder line = new StringBuilder("  ");
            for (int i = 0; i < widths.length; i++) {
                String column = flagColumns.get(row).get(i);
                line.append(column).append(" ".repeat(widths[i] - column.length() + 1));
            }
            out.println(line.append(helpTexts.get(row)));
        }
    }

    private String getArgDescription(int paramCount) {
        switch (paramCount) {
            case 0: return "";
            case 1: return "(requires: <value>)";
            case 2: return "(requires: <value1> <value2>)";
            case 3: return "(requires: <value1> <value2> <value3>)";
            case -1: return "(requires: <value1> [value2] ...)";
            default: return "";
        }
    }

    private List<String> flagColumns(String name, String flag, int paramCount) {
        List<String> columns = new ArrayList<>();
        if (!aliases.isEmpty()) {
            StringBuilder own = new StringBuilder();
            aliases.forEach((alias, target) -> {
                if (target.equals(name)) {
                    own.append(own.isEmpty() ? "" : " ").append(alias).append(",");
                }
            });
            columns.add(own.toString());
        }
        for (String prefix : prefixes) {
            columns.add(prefix + flag);
        }
        int last = columns.size() - 1;
        columns.set(last, columns.get(last) + getValuePlaceholders(paramCount));
        return columns;
    }

    private String getValuePlaceholders(int paramCount) {
        switch (paramCount) {
            case 1: return " <value>";
            case 2: return " <value1> <value2>";
            case 3: return " <value1> <value2> <value3>";
            case -1: return " <value1> [value2] ...";
            default: return "";
        }
    }

    private String formatFlag(String flag) {
        StringBuilder sb = new StringBuilder();
        for (String prefix : prefixes) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(prefix).append(flag);
        }
        return sb.toString();
    }

    /**
     * Checks all given arguments first, and triggers the registered CLI handlers if there are no errors.
     * Prints the help message if it was requested, or the errors if there are any, and runs nothing then
     *
     * @param args the raw arguments from your main method
     * @return if help was requested, and the errors
     */
    public ParseResult parse(String[] args) {
        if (isHelpRequested(args)) {
            printHelp();
            return new ParseResult(true, List.of());
        }

        List<Runnable> actions = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        resolve(args, actions, errors);

        if (errors.isEmpty()) {
            actions.forEach(Runnable::run);
        } else {
            errors.forEach(err == null ? System.err::println : err::println);
        }
        return new ParseResult(false, errors);
    }

    private boolean isHelpRequested(String[] args) {
        if (args.length == 0) {
            return true;
        }
        if (findCommand("help") != null) {
            return false;
        }
        for (String arg : args) {
            if ("help".equals(extractFlag(arg))) {
                return true;
            }
        }
        return false;
    }

    private void resolve(String[] args, List<Runnable> actions, List<String> errors) {
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            String flagName = extractFlag(arg);

            if (flagName == null) {
                errors.add("Unknown argument (missing prefix?): " + arg);
                continue;
            }

            CommandHandler command = findCommand(flagName);
            List<String> values = new ArrayList<>();

            int equals = flagName.indexOf('=');
            if (command == null && equals != -1) {
                command = findCommand(flagName.substring(0, equals));
                values.add(flagName.substring(equals + 1));
            }

            if (command == null) {
                errors.add("Unknown argument: " + arg);
                continue;
            }

            if (command.paramCount == 0 && !values.isEmpty()) {
                errors.add("Argument doesn't take a value: " + arg);
                continue;
            }

            boolean varArgs = command.paramCount == -1;
            while ((varArgs || values.size() < command.paramCount) && i + 1 < args.length && isValue(args[i + 1])) {
                values.add(args[++i]);
            }

            if (varArgs ? values.isEmpty() : values.size() < command.paramCount) {
                errors.add(missingValues(arg, command));
                continue;
            }

            Consumer<String[]> handler = command.handler;
            actions.add(() -> handler.accept(values.toArray(new String[0])));
        }
    }

    private String missingValues(String arg, CommandHandler command) {
        String message = (command.paramCount == 1 ? "Missing argument for " : "Missing arguments for ") + arg;
        if (command.paramCount == -1) {
            return message;
        }
        return message + System.lineSeparator()
                + "Expected: " + formatFlag(normalizeFlag(command.flag)) + getValuePlaceholders(command.paramCount);
    }
}
