// WorldPacker packs OTG presets into one jar for Fabric, NeoForge and Paper. OTG unpacks the presets of every jar that
// depends on it.
package main

import (
	"bufio"
	"errors"
	"fmt"
	"io"
	"os"
	"strings"
)

const usage = `Usage: worldpacker <preset folder or WorldPreset file>... [options]

Give any number of DimensionPreset folders and WorldPreset files (.yaml), in any order.
A picture (.png) becomes the logo in the mod list, a language file (.json) adds biome names.

  --name <text>      name in the mod list    needed for more than one preset
  --version <1.0>    version of the jar      needed for more than one preset
  --id <id>          id of the jar           made from the RegistryName or the name
  --author <text>    author in the mod list  taken from the presets
  --out <folder>     where the jar goes      next to the first preset`

type options struct {
	inputs                         []string
	name, version, id, author, out string
	help                           bool
	// ask gets a missing option from the user, or is nil when nobody can answer.
	ask func(question string) string
}

func main() {
	// Files dropped on the program in Windows open a window that closes together with it.
	os.Exit(execute(os.Args[1:], os.Stdin, os.Stdout, os.Stderr, ownsConsoleWindow()))
}

// execute runs the program and returns its exit code. In a window of its own it asks for missing options, and waits
// before the window closes.
func execute(args []string, in io.Reader, out, errOut io.Writer, window bool) int {
	stdin := bufio.NewReader(in)
	readLine := func(question string) string {
		fmt.Fprint(out, question)
		line, _ := stdin.ReadString('\n')
		return strings.TrimSpace(line)
	}
	opts, err := parse(args)
	if window {
		opts.ask = readLine
		defer readLine("\nPress Enter to close this window.")
	}
	if err == nil && opts.help {
		fmt.Fprintln(out, usage)
		return 0
	}
	if err == nil {
		err = run(opts, out)
	}
	if err != nil {
		fmt.Fprintln(errOut, err)
		return 1
	}
	return 0
}

func parse(args []string) (options, error) {
	var opts options
	values := map[string]*string{"--name": &opts.name, "--version": &opts.version, "--id": &opts.id, "--author": &opts.author, "--out": &opts.out}
	for i := 0; i < len(args); i++ {
		if args[i] == "-h" || args[i] == "--help" {
			return options{help: true}, nil
		}
		if !strings.HasPrefix(args[i], "--") {
			opts.inputs = append(opts.inputs, args[i])
			continue
		}
		option, value, hasValue := strings.Cut(args[i], "=")
		target, known := values[option]
		if !known {
			return opts, fmt.Errorf("There is no option %s.\n\n%s", option, usage)
		}
		if !hasValue {
			if i++; i == len(args) {
				return opts, fmt.Errorf("%s needs a value.", option)
			}
			value = args[i]
		}
		*target = value
	}
	if len(opts.inputs) == 0 {
		return opts, errors.New(usage)
	}
	return opts, nil
}
