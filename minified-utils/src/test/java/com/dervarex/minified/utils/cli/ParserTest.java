package com.dervarex.minified.utils.cli;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ParserTest {
    Parser parser;
    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;

    @BeforeEach
    public void setup() {
        // Capture System.out and System.err
        System.setOut(new PrintStream(outContent));
        System.setErr(new PrintStream(errContent));

        parser = new Parser("--", "-", "!");
        parser.register("hello", "Print hello world", () -> {
            System.out.println("Hello World!");
        });
        parser.register("onearg", "Print a single argument", (String arg) -> {
            System.out.println("Given Argument: " + arg);
        });

        parser.setDescription("Test for minified's CLI Parsing Utility");

        parser.addPrefix("1"); // I absolutely do not recommend you to use 1 as prefix, since this breaks any numbers starting with 1, but we're testing it anyway

        parser.register("add", "Add two numbers together", (String a, String b) -> {
            int result = Integer.parseInt(a) + Integer.parseInt(b);
            System.out.println(a + " + " + b + " = " + result);
        });
    }

    @AfterEach
    public void restoreStreams() {
        System.setOut(originalOut);
        System.setErr(originalErr);
        outContent.reset();
        errContent.reset();
    }


    @Test
    public void commandsWorkWithEveryPrefix() {
        parser.parse(new String[]{"-hello"});
        assertEquals("Hello World!\n", outContent.toString(), "Should work with - prefix");

        outContent.reset();
        parser.parse(new String[]{"!hello"});
        assertEquals("Hello World!\n", outContent.toString(), "Should work with ! prefix");

        outContent.reset();
        parser.parse(new String[]{"1hello"});
        assertEquals("Hello World!\n", outContent.toString(), "Should work with 1 prefix");
    }

    @Test
    public void saysWhichCommandIsMissingItsArgument() {
        parser.parse(new String[]{"--onearg"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Missing argument"), "Should show missing argument error");
        assertTrue(errOutput.contains("--onearg"), "Should show which command is missing argument");
    }

    @Test
    public void flagsAreNotTakenAsArguments() {
        parser.parse(new String[]{"--onearg", "--hello"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Missing argument"), "Should not treat flag as argument");
    }

    @Test
    public void complainsWhenOneOfTwoArgumentsIsMissing() {
        parser.parse(new String[]{"--add", "5"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Missing arguments"), "Should show missing arguments error");
    }

    @Test
    public void complainsWhenBothArgumentsAreMissing() {
        parser.parse(new String[]{"--add"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Missing arguments"), "Should show missing arguments error");
    }

    @Test
    public void unknownCommandsAreReported() {
        parser.parse(new String[]{"--nonexistent"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Unknown argument"), "Should show unknown argument error");
        assertTrue(errOutput.contains("--nonexistent"), "Should show the unknown command");
    }

    @Test
    public void severalCommandsRunInOrder() {
        parser.parse(new String[]{"--hello", "--onearg", "world", "--add", "20", "5"});

        String output = outContent.toString();
        System.out.println("Actual output: " + output); // Debug output

        assertTrue(output.contains("Hello World!"), "Should execute hello");
        assertTrue(output.contains("Given Argument: world"), "Should execute onearg");
        assertTrue(output.contains("20 + 5 = 25"), "Should execute add");

        // Check order
        String[] lines = output.split("\n");
        assertEquals(3, lines.length, "Should have 3 lines of output");
        assertEquals("Hello World!", lines[0], "Hello should be first");
        assertEquals("Given Argument: world", lines[1], "onearg should be second");
        assertEquals("20 + 5 = 25", lines[2], "add should be third");
    }

    @Test
    public void prefixesCanBeMixed() {
        parser.parse(new String[]{"-hello", "!onearg", "test", "1add", "7", "2"});

        String output = outContent.toString();
        assertTrue(output.contains("Hello World!"), "Should execute -hello");
        assertTrue(output.contains("Given Argument: test"), "Should execute !onearg");
        assertTrue(output.contains("7 + 2 = 9"), "Should execute 1add");
    }

    @Test
    public void exceptionsFromCommandsAreNotSwallowed() {
        assertThrows(NumberFormatException.class, () -> {
            parser.parse(new String[]{"--add", "abc", "def"});
        }, "Should throw NumberFormatException for invalid numbers");
    }

    @Test
    public void registrationsCanBeChained() {
        parser.register("test1", "Test 1", () -> System.out.println("Test 1"))
                .register("test2", "Test 2", () -> System.out.println("Test 2"))
                .register("test3", "Test 3", () -> System.out.println("Test 3"));

        parser.parse(new String[]{"--test1", "--test2", "--test3"});

        String output = outContent.toString();
        assertTrue(output.contains("Test 1"), "Should execute test1");
        assertTrue(output.contains("Test 2"), "Should execute test2");
        assertTrue(output.contains("Test 3"), "Should execute test3");
    }

    @Test
    public void registeringACommandAgainIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> parser.register("hello", () -> System.out.println("Overwritten Hello!")));
        assertThrows(IllegalArgumentException.class, () -> parser.register("--hello", () -> {}), "Should ignore the prefix");

        parser.parse(new String[]{"--hello"});

        assertEquals("Hello World!\n", outContent.toString(), "Should keep the first handler");
    }

    @Test
    public void registeringACommandAgainAfterAddingItsPrefixIsRejected() {
        Parser late = new Parser();
        late.register("-verbose", () -> {});
        late.addPrefix("-");

        assertThrows(IllegalArgumentException.class, () -> late.register("verbose", () -> {}));
    }

    @Test
    public void tooFewValuesAreOnlyOneError() {
        parser.register("concat", "Concatenate three strings", (String a, String b, String c) -> System.out.println(a + b + c));

        ParseResult result = parser.parse(new String[]{"--add", "5", "--concat", "a", "b"});
        assertEquals(2, result.errors().size(), "Should be one error per argument");
        assertTrue(result.errors().get(0).startsWith("Missing arguments for --add"));
        assertTrue(result.errors().get(1).startsWith("Missing arguments for --concat"));
    }

    @Test
    public void argumentsCanContainSpaces() {
        parser.parse(new String[]{"--onearg", "Hello World"});

        assertEquals("Given Argument: Hello World\n", outContent.toString(),
                "Should handle spaces in arguments");
    }

    @Test
    public void helpListsEveryCommand() {
        parser.parse(new String[]{"--help"});

        String output = outContent.toString();
        assertTrue(output.contains("Usage:"), "Should show usage information");
        assertTrue(output.contains("Test for minified's CLI Parsing Utility"), "Should show description");
        assertTrue(output.contains("hello"), "Should list hello command");
        assertTrue(output.contains("onearg"), "Should list onearg command");
        assertTrue(output.contains("add"), "Should list add command");
        assertTrue(output.contains("help"), "Should list help command");
    }

    @Test
    public void showsTheHelpWithoutArguments() {
        parser.parse(new String[]{});

        String output = outContent.toString();
        assertTrue(output.contains("Usage:"), "Should show help when no arguments given");
    }

    @Test
    public void helpShowsTheProgramName() {
        parser.setProgram("myprogram");
        parser.parse(new String[]{"--help"});

        String output = outContent.toString();
        assertTrue(output.contains("Usage: myprogram"), "Should show custom program name");
    }

    @Test
    public void argumentsWithoutAPrefixAreReported() {
        parser.parse(new String[]{"hello"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Unknown argument"), "Should show error for argument without prefix");
        assertTrue(errOutput.contains("missing prefix"), "Should mention missing prefix");
    }

    @Test
    public void varArgsTakeEveryArgument() {
        parser.registerVarArgs("echo", "Echo all arguments", args -> {
            System.out.println(String.join(" ", args));
        });

        parser.parse(new String[]{"--echo", "Hello", "World", "from", "CLI"});

        assertEquals("Hello World from CLI\n", outContent.toString(), "Should echo all arguments");
    }

    @Test
    public void varArgsNeedAtLeastOneArgument() {
        parser.registerVarArgs("echo", "Echo all arguments", args -> {
            System.out.println(String.join(" ", args));
        });

        parser.parse(new String[]{"--echo"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Missing arguments"), "Should show error for missing varargs");
    }

    @Test
    public void commandsCanTakeThreeArguments() {
        parser.register("concat", "Concatenate three strings", (String a, String b, String c) -> {
            System.out.println(a + b + c);
        });

        parser.parse(new String[]{"--concat", "foo", "bar", "baz"});

        assertEquals("foobarbaz\n", outContent.toString(), "Should concatenate three arguments");
    }

    @Test
    public void complainsWhenSomeOfThreeArgumentsAreMissing() {
        parser.register("concat", "Concatenate three strings", (String a, String b, String c) -> {
            System.out.println(a + b + c);
        });

        parser.parse(new String[]{"--concat", "foo"});

        String errOutput = errContent.toString();
        assertTrue(errOutput.contains("Missing arguments"), "Should show error for missing arguments");
    }

    @Test
    public void usesTwoDashesAndNoDescriptionByDefault() {
        Parser plain = new Parser();
        plain.register("ping", () -> System.out.println("pong"));

        plain.parse(new String[]{"--ping"});
        plain.parse(new String[]{"--help"});

        String output = outContent.toString();
        assertTrue(output.startsWith("pong"), "Should use -- when no prefix is given");
        assertTrue(output.contains("No description"), "Should say so when there is no help text");
    }

    @Test
    public void varArgsStopAtTheNextFlag() {
        parser.registerVarArgs("echo", "Echo all arguments", args -> {
            System.out.println(String.join(" ", args));
        });

        parser.parse(new String[]{"--echo", "Hello", "there", "--hello"});

        assertEquals("Hello there\nHello World!\n", outContent.toString(), "Should hand the next flag to its own command");
    }

    @Test
    public void testSetPrefixesWithoutPrefixesUsesTheDefault() {
        Parser plain = new Parser("-").setPrefixes();
        plain.register("ping", "Ping", () -> System.out.println("pong"));

        plain.parse(new String[]{"--ping"});
        plain.parse(new String[]{"--help"});

        String output = outContent.toString();
        assertTrue(output.startsWith("pong"), "Should fall back to --");
        assertTrue(output.contains("  --ping Ping"), "Should print the help message");
    }

    @Test
    public void testHelpWithCommaInPrefix() {
        Parser comma = new Parser(", ", "--");
        comma.register("ping", "Ping", () -> System.out.println("pong"));

        comma.parse(new String[]{"--help"});

        assertTrue(outContent.toString().contains("  , ping --ping Ping"), "Should not split the prefix");
    }

    @Test
    public void testPrefixAddedAfterRegister() {
        Parser late = new Parser();
        late.register("-verbose", "More output", () -> System.out.println("verbose"));
        late.addPrefix("-");

        late.parse(new String[]{"-verbose", "--verbose"});
        assertEquals("verbose\nverbose\n", outContent.toString(), "Should work with both prefixes");

        outContent.reset();
        late.parse(new String[]{"--help"});
        assertTrue(outContent.toString().contains("  --verbose -verbose More output"), "Should show the name without the prefix");
    }

    @Test
    public void testPrefixesReplacedAfterRegister() {
        Parser late = new Parser();
        late.register("--ping", () -> System.out.println("pong"));
        late.setPrefixes("-");

        late.parse(new String[]{"-ping"});

        assertEquals("pong\n", outContent.toString(), "Should work with the new prefix");
    }

    @Test
    public void testAddedPrefixKeepsNamesThatStartWithIt() {
        Parser late = new Parser();
        late.register("1ping", () -> System.out.println("pong"));
        late.addPrefix("1");

        late.parse(new String[]{"--1ping"});

        assertEquals("pong\n", outContent.toString(), "Should still find the full name");
    }

    @Test
    public void testOwnHelpWithPrefixAddedAfterRegister() {
        Parser late = new Parser();
        late.register("-help", () -> System.out.println("my help"));
        late.addPrefix("-");

        late.parse(new String[]{"-help"});

        assertEquals("my help\n", outContent.toString(), "Should not show the generated help");
    }

    @Test
    public void testNegativeNumbersAsValues() {
        parser.registerVarArgs("echo", "Echo all arguments", args -> System.out.println(String.join(" ", args)));
        parser.register("concat", "Concatenate three strings", (String a, String b, String c) -> System.out.println(a + b + c));

        parser.parse(new String[]{"--onearg", "-5", "--add", "-20", "-3", "--concat", "-2", "x", "-4",
                "--echo", "-1.5", "-.5", "-2e-3", "-hello"});

        assertEquals("Given Argument: -5\n-20 + -3 = -23\n-2x-4\n-1.5 -.5 -2e-3\nHello World!\n", outContent.toString());
        assertEquals("", errContent.toString(), "Should not complain about negative numbers");
    }

    @Test
    public void testRegisteredNumberIsNotAValue() {
        parser.register("5", "Five", () -> System.out.println("five"));

        parser.parse(new String[]{"--onearg", "-5"});

        assertTrue(errContent.toString().contains("Missing argument for --onearg"), "Should not take the argument as value");

        parser.parse(new String[]{"-5"});
        assertEquals("five\n", outContent.toString(), "Should run the argument named 5");
    }

    @Test
    public void testNegativeNumberWithoutArgumentIsUnknown() {
        parser.parse(new String[]{"-5"});

        assertTrue(errContent.toString().contains("Unknown argument: -5"), "Should still show unknown argument error");
    }

    @Test
    public void testNumberLikeTextIsNotAValue() {
        parser.parse(new String[]{"--onearg", "-5abc"});

        assertTrue(errContent.toString().contains("Missing argument for --onearg"), "Should only allow real numbers");
    }

    @Test
    public void runsEverythingWithoutErrors() {
        ParseResult result = parser.parse(new String[]{"--hello", "--add", "2", "3"});

        assertTrue(result.isSuccess());
        assertFalse(result.helpRequested());
        assertEquals("Hello World!\n2 + 3 = 5\n", outContent.toString());
    }

    @Test
    public void runsNothingWithErrors() {
        ParseResult result = parser.parse(new String[]{"--hello", "--typo", "--onearg"});

        assertFalse(result.isSuccess());
        assertEquals(2, result.errors().size(), "Should collect all errors");
        assertEquals("Unknown argument: --typo", result.errors().get(0));
        assertTrue(result.errors().get(1).startsWith("Missing argument for --onearg"));
        assertEquals("", outContent.toString(), "Should not run hello");
        assertEquals(String.join(System.lineSeparator(), result.errors()) + System.lineSeparator(), errContent.toString(), "Should print the errors");
    }

    @Test
    public void reportsThatHelpWasRequested() {
        assertTrue(parser.parse(new String[]{"--hello", "--help"}).helpRequested());
        assertTrue(outContent.toString().startsWith("Usage:"), "Should print help and not run hello");
        assertTrue(parser.parse(new String[0]).helpRequested(), "Should be the same without arguments");
    }

    @Test
    public void helpAndErrorsGoToTheGivenOutput() {
        ByteArrayOutputStream help = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        parser.setOutput(new PrintStream(help), new PrintStream(errors));

        parser.printHelp();
        parser.parse(new String[]{"--typo"});

        assertTrue(help.toString().contains("Print hello world"));
        assertTrue(errors.toString().contains("Unknown argument: --typo"));
        assertEquals("", outContent.toString());
        assertEquals("", errContent.toString());

        parser.setOutput(null, null).printHelp();
        assertTrue(outContent.toString().contains("Print hello world"), "Should use System.out again");
    }

    @Test
    public void emptyNamesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> parser.register(null, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> parser.register("", () -> {}));
        assertThrows(IllegalArgumentException.class, () -> parser.register("--", () -> {}));
    }

    @Test
    public void emptyPrefixesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Parser(""));
        assertThrows(IllegalArgumentException.class, () -> parser.addPrefix(null));
        assertThrows(IllegalArgumentException.class, () -> parser.setPrefixes("+", ""));

        parser.parse(new String[]{"--hello"});
        assertEquals("Hello World!\n", outContent.toString(), "Should keep the old prefixes");
    }

    @Test
    public void valuesCanFollowAnEqualsSign() {
        parser.parse(new String[]{"--onearg=test", "--onearg=--hello", "--onearg=a=b", "--onearg=", "--hello"});

        assertEquals("Given Argument: test\nGiven Argument: --hello\nGiven Argument: a=b\nGiven Argument: \nHello World!\n",
                outContent.toString());
        assertEquals("", errContent.toString());
    }

    @Test
    public void otherValuesFollowTheOneAfterTheEqualsSign() {
        parser.registerVarArgs("echo", "Echo all arguments", args -> System.out.println(String.join(" ", args)));

        parser.parse(new String[]{"--add=5", "3", "--echo=-a", "b", "c", "--echo=d"});

        assertEquals("5 + 3 = 8\n-a b c\nd\n", outContent.toString());
    }

    @Test
    public void equalsSignStillNeedsEnoughValues() {
        ParseResult result = parser.parse(new String[]{"--add=5", "--hello"});

        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).startsWith("Missing arguments for --add=5"));
    }

    @Test
    public void argumentsWithoutValuesRejectTheEqualsSign() {
        assertEquals(List.of("Argument doesn't take a value: --hello=yes"), parser.parse(new String[]{"--hello=yes"}).errors());
        assertEquals(List.of("Unknown argument: --typo=yes"), parser.parse(new String[]{"--typo=yes"}).errors());
    }

    @Test
    public void namesCanContainAnEqualsSign() {
        parser.register("a=b", () -> System.out.println("a=b"));

        parser.parse(new String[]{"--a=b"});

        assertEquals("a=b\n", outContent.toString());
    }

    private Parser withAliases() {
        return new Parser()
                .register("version", "Version to launch", (String v) -> System.out.println("version " + v))
                .register("offline", "No network", () -> System.out.println("offline"))
                .register("plain", "No alias", () -> System.out.println("plain"))
                .alias("version", "-v", "-V")
                .alias("--offline", "-o")
                .alias("help", "-h");
    }

    @Test
    public void aliasesRunTheirArgument() {
        withAliases().parse(new String[]{"-v", "1", "-V=-2", "--version", "3", "-o"});

        assertEquals("version 1\nversion -2\nversion 3\noffline\n", outContent.toString());
        assertEquals("", errContent.toString());
    }

    @Test
    public void onlyTheExactAliasIsNotAValue() {
        withAliases().parse(new String[]{"-v", "-Xmx4G"});
        assertEquals("version -Xmx4G\n", outContent.toString(), "Should still take other values with a dash");

        assertEquals(1, withAliases().parse(new String[]{"-v", "-o"}).errors().size(), "Should not take an alias as value");
        assertEquals(List.of("Unknown argument: --v"), withAliases().parse(new String[]{"--v"}).errors());
    }

    @Test
    public void helpCanHaveAnAliasAndShowsAllOfThem() {
        assertTrue(withAliases().parse(new String[]{"-h"}).helpRequested());

        String output = outContent.toString();
        assertTrue(output.contains("  -h,     --help            Show this help message"), output);
        assertTrue(output.contains("  -v, -V, --version <value> Version to launch"), output);
        assertTrue(output.contains("          --plain           No alias"), output);
    }

    @Test
    public void ownHelpKeepsItsAlias() {
        Parser own = new Parser().alias("help", "-h").register("help", () -> System.out.println("my help"));

        assertFalse(own.parse(new String[]{"-h"}).helpRequested());
        assertEquals("my help\n", outContent.toString());
    }

    @Test
    public void aliasesWorkWhenPrefixesChange() {
        Parser late = new Parser().register("-verbose", () -> System.out.println("verbose")).alias("-verbose", "-v").addPrefix("-");

        late.parse(new String[]{"-v", "-verbose"});

        assertEquals("verbose\nverbose\n", outContent.toString());
    }

    @Test
    public void wrongAliasesAreRejected() {
        Parser aliased = withAliases();
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("unknown", "-u"));
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("plain", "-o"), "Should not take it from offline");
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("plain", "--offline"));
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("plain", "--help"));
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("plain", "p"));
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("plain", ""));
        assertThrows(IllegalArgumentException.class, () -> aliased.alias("plain", "--new").register("new", () -> {}));
    }
}
