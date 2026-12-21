/* savediag.c - save-game diagnostics: <user dir>/savediag.log, exported by the launcher. */
#include "tmrt.h"
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <errno.h>
#include <time.h>
#include <unistd.h>

extern char g_user_dir[];
static pthread_mutex_t sd_mu = PTHREAD_MUTEX_INITIALIZER;
static FILE *sd_fp;
static int sd_lines;

void tm_sd(const char *fmt, ...) {
    int saved = errno;
    pthread_mutex_lock(&sd_mu);
    if (!sd_fp && g_user_dir[0]) {
        char p[1100], old[1100];
        snprintf(p, sizeof p, "%s/savediag.log", g_user_dir);
        snprintf(old, sizeof old, "%s/savediag.prev.log", g_user_dir);
        rename(p, old);
        sd_fp = fopen(p, "w");
    }
    if (sd_fp && sd_lines < 6000) {
        time_t t = time(NULL); struct tm tmv; localtime_r(&t, &tmv);
        fprintf(sd_fp, "%02d:%02d:%02d ", tmv.tm_hour, tmv.tm_min, tmv.tm_sec);
        va_list ap; va_start(ap, fmt); vfprintf(sd_fp, fmt, ap); va_end(ap);
        fputc('\n', sd_fp);
        if (++sd_lines == 6000) fputs("line limit reached\n", sd_fp);
        fflush(sd_fp);
    }
    pthread_mutex_unlock(&sd_mu);
    errno = saved;
}

/* Can the app itself create, write and delete a file in the save folder? */
void tm_sd_probe(void) {
    const char *dir = getenv("DISHONORED_SAVES_DIR");
    tm_sd("user dir: %s", g_user_dir);
    tm_sd("DISHONORED_SAVES_DIR: %s", dir ? dir : "(unset)");
    if (!dir || !*dir) return;
    char p[1100]; snprintf(p, sizeof p, "%s/.probe", dir);
    FILE *f = fopen(p, "wb");
    if (!f) { tm_sd("PROBE open FAILED: %s", strerror(errno)); return; }
    size_t w = fwrite("probe", 1, 5, f);
    int c = fclose(f);
    tm_sd("PROBE wrote %zu/5 bytes, close=%d -> %s", w, c, w == 5 && !c ? "OK" : "FAILED");
    unlink(p);
}
