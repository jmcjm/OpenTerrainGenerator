//go:build !windows

package main

func ownsConsoleWindow() bool { return false }
