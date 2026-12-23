package mobilecore

import (
	"encoding/binary"
	"os"
	"strconv"
	"sync"
)

// Facts about the El Torito boot record of an ISO image.
//
// iPXE boots an ISO over the network by reading it like a CD: the sectors
// are 2048 bytes big and the BIOS function for CHS is turned off, because
// a CD has no heads and no cylinders. A boot image that reads with CHS
// stops at its first disk access and the user only sees a black screen.
// The values below are what a BIOS finds in the image, so the log can say
// why the boot does not happen.

// Places and sizes that the ISO 9660 and the El Torito specification use.
const (
	isoSectorSize    = 2048
	isoVolumeOffset  = 16 * isoSectorSize
	isoRecordOffset  = 17 * isoSectorSize
	isoCatalogOffset = 71
)

// isoBoot holds what an ISO image offers to a BIOS.
type isoBoot struct {
	CatalogLBA    uint32
	Platform      byte
	Signature     uint16
	ImageLBA      uint32
	ImageBlocks   int
	Media         byte
	UsesCHS       bool
	HasBootSector bool
}

// inspectISO reads the El Torito boot record of an ISO image the way a
// BIOS reads it. The second result is false for a file that is not an
// ISO image with a boot record.
func inspectISO(path string) (isoBoot, bool) {
	var result isoBoot
	file, err := os.Open(path)
	if err != nil {
		return result, false
	}
	defer file.Close()

	// The primary volume descriptor and the boot record behind it.
	volume := make([]byte, isoSectorSize)
	if _, err = file.ReadAt(volume, isoVolumeOffset); err != nil {
		return result, false
	}
	if volume[0] != 1 || string(volume[1:6]) != "CD001" {
		return result, false
	}
	record := make([]byte, isoSectorSize)
	if _, err = file.ReadAt(record, isoRecordOffset); err != nil {
		return result, false
	}
	if record[0] != 0 || string(record[1:6]) != "CD001" {
		return result, false
	}
	result.CatalogLBA = binary.LittleEndian.Uint32(record[isoCatalogOffset : isoCatalogOffset+4])

	// The boot catalog: the validation entry first, the boot entry of a
	// BIOS right behind it.
	catalog := make([]byte, isoSectorSize)
	if _, err = file.ReadAt(catalog, int64(result.CatalogLBA)*isoSectorSize); err != nil {
		return result, false
	}
	result.Platform = catalog[1]
	result.Signature = binary.LittleEndian.Uint16(catalog[30:32])
	if catalog[32] != 0x88 {
		return result, false
	}
	result.Media = catalog[33]
	result.ImageBlocks = int(binary.LittleEndian.Uint16(catalog[38:40]))
	result.ImageLBA = binary.LittleEndian.Uint32(catalog[40:44])

	// The boot image itself, counted in blocks of 512 bytes.
	if result.ImageBlocks > 0 {
		image := make([]byte, result.ImageBlocks*512)
		if _, err = file.ReadAt(image, int64(result.ImageLBA)*isoSectorSize); err != nil {
			return result, false
		}
		result.UsesCHS = usesCHSRead(image)
	}

	// The first sector of a disk image holds the boot sector.
	sector := make([]byte, 512)
	if _, err = file.ReadAt(sector, 0); err == nil {
		result.HasBootSector = sector[510] == 0x55 && sector[511] == 0xaa
	}
	return result, true
}

// usesCHSRead reports whether the boot image reads sectors with the CHS
// BIOS call (INT 13, AH=02). The call itself is the two bytes CD 13 and
// the number of the function is set in the bytes before it.
func usesCHSRead(image []byte) bool {
	for i := 1; i+1 < len(image); i++ {
		if image[i] != 0xcd || image[i+1] != 0x13 {
			continue
		}
		for back := 1; back < 8 && back < i; back++ {
			at := i - back
			if image[at] == 0xb4 && image[at+1] == 0x02 {
				return true
			}
			if image[at] == 0xb8 && image[at+1] == 0x01 && image[at+2] == 0x02 {
				return true
			}
		}
	}
	return false
}

// Verdict says what a BIOS does with the image.
func (b isoBoot) Verdict() string {
	switch {
	case b.UsesCHS:
		return "the boot image reads with chs and iPXE has no chs for a cd, so it cannot boot in bios mode"
	case b.HasBootSector:
		return "the first sector holds a boot sector, so the image boots as a disk"
	default:
		return "the first sector is empty, so the image boots through the el torito record"
	}
}

// isoReportCache remembers which ISO files were already reported, so the
// analysis runs once per file and not once per request.
type isoReportCache struct {
	mu       sync.Mutex
	reported map[string]bool
}

// report tells the log what an ISO file offers to a BIOS. The client asks
// for the same file many times, the file is read once.
func (c *isoReportCache) report(path string, sink *eventSink) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.reported[path] {
		return
	}
	c.reported[path] = true
	boot, ok := inspectISO(path)
	if !ok {
		return
	}
	sink.emit("info", "http", "iso_boot_image", map[string]string{
		"bootSector":  strconv.FormatBool(boot.HasBootSector),
		"catalogLBA":  strconv.FormatUint(uint64(boot.CatalogLBA), 10),
		"chsRead":     strconv.FormatBool(boot.UsesCHS),
		"imageBlocks": strconv.Itoa(boot.ImageBlocks),
		"imageLBA":    strconv.FormatUint(uint64(boot.ImageLBA), 10),
		"media":       strconv.Itoa(int(boot.Media)),
		"platform":    strconv.Itoa(int(boot.Platform)),
		"verdict":     boot.Verdict(),
	})
}
