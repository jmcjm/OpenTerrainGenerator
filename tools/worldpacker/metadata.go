package main

import (
	"bytes"
	"encoding/binary"
	"encoding/json/jsontext"
	"encoding/json/v2"
	"fmt"
	"strings"
	"unicode"
)

// reservedIds belong to the game, a loader or OTG itself, or are words of Java: NeoForge uses the id as the name of a
// Java module, which cannot be one. Paper refuses its own names.
var reservedIds = strings.Fields(`
	minecraft java fabricloader fabric neoforge forge bukkit mojang spigot paper otg otg_default
	abstract assert boolean break byte case catch char class const continue default do double else enum extends false final
	finally float for goto if implements import instanceof int interface long native new null package private protected
	public return short static strictfp super switch synchronized this throw throws transient true try void volatile while`)

type metadata struct {
	id, name, version, author, description, logo string
}

type jarFile struct {
	name    string
	content []byte
}

// loaderFiles returns what Fabric, NeoForge and Paper need to accept the jar. OTG unpacks presets since 0.5; the "-" lets
// Fabric accept test versions such as 0.5-dev1 too. Paper cannot ask for a version.
func (m metadata) loaderFiles() ([]jarFile, error) {
	m.name, m.author, m.description = printable(m.name), printable(m.author), printable(m.description)
	fabric, err := m.fabric()
	if err != nil {
		return nil, err
	}
	mainClass := "otgpreset." + m.id + ".PresetPlugin"
	return []jarFile{
		{"META-INF/MANIFEST.MF", []byte("Manifest-Version: 1.0\n")},
		{"fabric.mod.json", fabric},
		{"META-INF/neoforge.mods.toml", []byte(m.neoForge())},
		{"paper-plugin.yml", []byte(m.paper(mainClass))},
		{strings.ReplaceAll(mainClass, ".", "/") + ".class", paperPlugin(mainClass)},
	}, nil
}

func (m metadata) fabric() ([]byte, error) {
	return json.Marshal(struct {
		SchemaVersion int               `json:"schemaVersion"`
		Id            string            `json:"id"`
		Version       string            `json:"version"`
		Name          string            `json:"name"`
		Description   string            `json:"description"`
		Authors       []string          `json:"authors"`
		Icon          string            `json:"icon,omitzero"`
		Environment   string            `json:"environment"`
		Depends       map[string]string `json:"depends"`
	}{1, m.id, m.version, m.name, m.description, []string{m.author}, m.logo, "*", map[string]string{"otg": ">=0.5-"}}, jsontext.WithIndent("  "))
}

func (m metadata) neoForge() string {
	logo := ""
	if m.logo != "" {
		logo = "logoFile = " + quote(m.logo) + "\n"
	}
	return fmt.Sprintf(`modLoader = "javafml"
loaderVersion = "[1,)"
license = "See the description of the preset"

[[mods]]
modId = %s
version = %s
displayName = %s
authors = %s
description = %s
%s
[[dependencies.%s]]
modId = "otg"
type = "required"
versionRange = "[0.5,)"
ordering = "NONE"
side = "BOTH"
`, quote(m.id), quote(m.version), quote(m.name), quote(m.author), quote(m.description), logo, m.id)
}

func (m metadata) paper(mainClass string) string {
	return fmt.Sprintf(`name: %s
version: %s
main: %s
api-version: "1.21"
description: %s
authors: [%s]
dependencies:
  server:
    OpenTerrainGenerator:
      load: BEFORE
      required: true
      join-classpath: false
`, quote(m.id), quote(m.version), mainClass, quote(m.description), quote(m.author))
}

// quote makes a JSON string, which TOML and YAML read the same way.
func quote(text string) string {
	quoted, err := json.Marshal(text)
	if err != nil {
		panic(err) // printable has removed what JSON refuses
	}
	return string(quoted)
}

// printable leaves out control characters and noncharacters, which not all of the three formats can have.
func printable(text string) string {
	return strings.Map(func(r rune) rune {
		if unicode.IsControl(r) || r&0xFFFE == 0xFFFE {
			return -1
		}
		return r
	}, strings.ToValidUTF8(text, "\uFFFD"))
}

// paperPlugin makes the class file of `public class PresetPlugin extends JavaPlugin {}`, because Paper loads no plugin
// without a main class. Its package has the id of the jar: two mods cannot share a package on NeoForge.
func paperPlugin(className string) []byte {
	var class bytes.Buffer
	class.Write([]byte{0xCA, 0xFE, 0xBA, 0xBE, 0, 0, 0, 65}) // Java 21
	class.Write([]byte{0, 10})                               // constants 1 to 9
	for _, text := range []string{strings.ReplaceAll(className, ".", "/"), "org/bukkit/plugin/java/JavaPlugin", "<init>", "()V", "Code"} {
		class.WriteByte(1)
		binary.Write(&class, binary.BigEndian, uint16(len(text)))
		class.WriteString(text)
	}
	class.Write([]byte{7, 0, 1, 7, 0, 2})                                            // 6 and 7: this class and its parent
	class.Write([]byte{12, 0, 3, 0, 4, 10, 0, 7, 0, 8})                              // 8 and 9: the constructor of the parent
	class.Write([]byte{0, 0x21, 0, 6, 0, 7, 0, 0, 0, 0})                             // public class, no interfaces and fields
	class.Write([]byte{0, 1, 0, 1, 0, 3, 0, 4, 0, 1, 0, 5, 0, 0, 0, 17, 0, 1, 0, 1}) // public constructor
	class.Write([]byte{0, 0, 0, 5, 0x2A, 0xB7, 0, 9, 0xB1, 0, 0, 0, 0, 0, 0})        // super(); return;
	return class.Bytes()
}
