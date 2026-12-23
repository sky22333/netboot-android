package mobilecore

import (
	"fmt"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

func newHTTPServer(cfg config, sink *eventSink) *http.Server {
	mux := http.NewServeMux()
	isoReports := &isoReportCache{reported: make(map[string]bool)}
	serveScript := func(response http.ResponseWriter, request *http.Request) {
		if request.Method != http.MethodGet && request.Method != http.MethodHead {
			response.WriteHeader(http.StatusMethodNotAllowed)
			return
		}
		response.Header().Set("Content-Type", "text/plain; charset=utf-8")
		response.Header().Set("Cache-Control", "no-store")
		if request.Method == http.MethodGet {
			_, _ = response.Write([]byte(cfg.IPXEScript))
		}
	}
	for _, name := range scriptNames {
		mux.HandleFunc("/"+name, serveScript)
	}
	mux.HandleFunc("/", func(response http.ResponseWriter, request *http.Request) {
		if request.Method != http.MethodGet && request.Method != http.MethodHead {
			response.WriteHeader(http.StatusMethodNotAllowed)
			return
		}
		name := strings.TrimPrefix(request.URL.Path, "/")
		path, err := safeReadPath(cfg.Root, name)
		if err != nil {
			http.NotFound(response, request)
			return
		}
		file, err := os.Open(path)
		if err != nil {
			http.NotFound(response, request)
			return
		}
		defer file.Close()
		info, err := file.Stat()
		if err != nil {
			http.NotFound(response, request)
			return
		}
		if strings.HasSuffix(strings.ToLower(name), ".iso") {
			isoReports.report(path, sink)
		}
		response.Header().Set("X-Content-Type-Options", "nosniff")
		response.Header().Set("Content-Disposition", fmt.Sprintf("inline; filename=%q", filepath.Base(path)))
		http.ServeContent(response, request, info.Name(), info.ModTime(), file)
	})
	return &http.Server{
		Handler:           logHTTPRequests(mux, sink, newClientIdle()),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       30 * time.Second,
		WriteTimeout:      0,
		IdleTimeout:       60 * time.Second,
	}
}

type responseMetrics struct {
	http.ResponseWriter
	status int
	bytes  int64
}

func (r *responseMetrics) WriteHeader(status int) {
	if r.status == 0 {
		r.status = status
	}
	r.ResponseWriter.WriteHeader(status)
}

func (r *responseMetrics) Write(content []byte) (int, error) {
	if r.status == 0 {
		r.status = http.StatusOK
	}
	n, err := r.ResponseWriter.Write(content)
	r.bytes += int64(n)
	return n, err
}

func logHTTPRequests(next http.Handler, sink *eventSink, idle *clientIdle) http.Handler {
	return http.HandlerFunc(func(response http.ResponseWriter, request *http.Request) {
		started := time.Now()
		client := clientAddress(request)
		thinking, known := idle.since(client, started)
		metrics := &responseMetrics{ResponseWriter: response}
		next.ServeHTTP(metrics, request)
		idle.mark(client, time.Now())
		status := metrics.status
		if status == 0 {
			status = http.StatusOK
		}
		level := "info"
		if status >= http.StatusBadRequest {
			level = "warning"
		}
		arguments := map[string]string{
			"bytes":    fmt.Sprint(metrics.bytes),
			"client":   client,
			"duration": fmt.Sprint(time.Since(started).Milliseconds()),
			"method":   request.Method,
			"path":     request.URL.Path,
			"range":    request.Header.Get("Range"),
			"status":   fmt.Sprint(status),
		}
		if known {
			arguments["idleMs"] = fmt.Sprint(thinking.Milliseconds())
		}
		sink.emit(level, "http", "http_request", arguments)
	})
}

// clientIdle remembers when a client was served last, so the time the
// client needed to come up with the next request can be told apart from
// the time the server needed to answer it. A BIOS that pulls an image in
// many small pieces is slow because of the client and not because of the
// phone, and only both numbers together say which one it is.
type clientIdle struct {
	mu   sync.Mutex
	last map[string]time.Time
}

// idleForgetAfter is how long a client is remembered without a request.
const idleForgetAfter = 10 * time.Minute

func newClientIdle() *clientIdle {
	return &clientIdle{last: make(map[string]time.Time)}
}

// since returns the time since the client was served last and whether the
// client was served at all.
func (c *clientIdle) since(client string, now time.Time) (time.Duration, bool) {
	c.mu.Lock()
	defer c.mu.Unlock()
	previous, seen := c.last[client]
	if !seen {
		return 0, false
	}
	return now.Sub(previous), true
}

// mark remembers the moment the client was served.
func (c *clientIdle) mark(client string, at time.Time) {
	c.mu.Lock()
	defer c.mu.Unlock()
	c.last[client] = at
	for address, seen := range c.last {
		if at.Sub(seen) > idleForgetAfter {
			delete(c.last, address)
		}
	}
}

func clientAddress(request *http.Request) string {
	value := request.RemoteAddr
	if index := strings.LastIndex(value, ":"); index > 0 {
		return strings.Trim(value[:index], "[]")
	}
	return value
}
