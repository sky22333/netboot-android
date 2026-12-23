package mobilecore

import (
	"encoding/binary"
	"os"
	"path/filepath"
	"testing"
)

// writeTestISO writes a small ISO image with an El Torito boot record and
// returns its path.
func writeTestISO(t *testing.T, bootImage []byte, bootSector bool) string {
	t.Helper()
	path := filepath.Join(t.TempDir(), "image.iso")
	image := make([]byte, 24*2048)
	copy(image[16*2048:], []byte{1})
	copy(image[16*2048+1:], []byte("CD001"))
	copy(image[17*2048:], []byte{0})
	copy(image[17*2048+1:], []byte("CD001"))
	binary.LittleEndian.PutUint32(image[17*2048+71:], 22)
	catalog := image[22*2048:]
	catalog[0] = 1
	catalog[1] = 0
	binary.LittleEndian.PutUint16(catalog[30:], 0xaa55)
	catalog[32] = 0x88
	catalog[33] = 0
	binary.LittleEndian.PutUint16(catalog[38:], uint16(len(bootImage)/512))
	binary.LittleEndian.PutUint32(catalog[40:], 23)
	copy(image[23*2048:], bootImage)
	if bootSector {
		image[510] = 0x55
		image[511] = 0xaa
	}
	if err := os.WriteFile(path, image, 0o600); err != nil {
		t.Fatal(err)
	}
	return path
}

func TestInspectISOFindsBootRecord(t *testing.T) {
	// A boot image that reads with chs, like the loader of the WinPE
	// images, and a boot sector in the first sector of the file.
	boot := make([]byte, 1024)
	boot[100] = 0xb4
	boot[101] = 0x02
	boot[102] = 0xcd
	boot[103] = 0x13
	result, ok := inspectISO(writeTestISO(t, boot, true))
	if !ok {
		t.Fatal("the boot record was not found")
	}
	if result.CatalogLBA != 22 || result.ImageLBA != 23 || result.ImageBlocks != 2 {
		t.Fatalf("unexpected boot record: %+v", result)
	}
	if result.Platform != 0 || result.Signature != 0xaa55 {
		t.Fatalf("unexpected validation entry: %+v", result)
	}
	if !result.UsesCHS || !result.HasBootSector {
		t.Fatalf("unexpected analysis: %+v", result)
	}
}

func TestInspectISOSeesEmptyFirstSector(t *testing.T) {
	boot := make([]byte, 512)
	boot[10] = 0xb4
	boot[11] = 0x42
	result, ok := inspectISO(writeTestISO(t, boot, false))
	if !ok {
		t.Fatal("the boot record was not found")
	}
	if result.UsesCHS || result.HasBootSector {
		t.Fatalf("unexpected analysis: %+v", result)
	}
}

func TestInspectISORejectsPlainFiles(t *testing.T) {
	path := filepath.Join(t.TempDir(), "plain.bin")
	if err := os.WriteFile(path, make([]byte, 64*1024), 0o600); err != nil {
		t.Fatal(err)
	}
	if _, ok := inspectISO(path); ok {
		t.Fatal("a plain file was taken for an ISO image")
	}
}
