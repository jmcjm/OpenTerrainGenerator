package main

import (
	"syscall"
	"unsafe"
)

// ownsConsoleWindow reports whether the window belongs to this program alone, so it was not started in a terminal.
func ownsConsoleWindow() bool {
	var processes [2]uint32
	count, _, _ := syscall.NewLazyDLL("kernel32.dll").NewProc("GetConsoleProcessList").Call(uintptr(unsafe.Pointer(&processes)), 2)
	return count == 1
}
