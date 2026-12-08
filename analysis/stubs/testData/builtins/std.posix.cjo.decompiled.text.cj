// IntelliJ API Decompiler stub source generated from a .cjo file
// Implementation of declarations is not available

package std.posix

import std.core.*

@Deprecated
public const O_RDONLY: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const O_RDWR: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const O_WRONLY: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const O_APPEND: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const O_CREAT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const O_EXCL: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const O_TRUNC: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IRUSR: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IWUSR: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IXUSR: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IRWXU: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IRGRP: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IWGRP: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IXGRP: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IRWXG: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IROTH: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IWOTH: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IXOTH: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IRWXO: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SEEK_SET: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SEEK_CUR: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SEEK_END: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFREG: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFDIR: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFCHR: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFBLK: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFIFO: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFLNK: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const S_IFSOCK: UInt32 = COMPILED_CODE /* compiled code */

@Deprecated
public const AT_EMPTY_PATH: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const AT_SYMLINK_FOLLOW: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const AT_FDCWD: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const AT_REMOVEDIR: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGHUP: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGINT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGQUIT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGILL: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGTRAP: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGABRT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGIOT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGBUS: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGFPE: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGKILL: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGUSR1: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGSEGV: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGUSR2: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGPIPE: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGALRM: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGTERM: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGSTKFLT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGCHLD: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGCONT: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGSTOP: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGTSTP: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGTTIN: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGTTOU: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGURG: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGXCPU: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGXFSZ: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGVTALRM: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGPROF: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGWINCH: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGIO: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGPWR: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const SIGSYS: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const R_OK: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const W_OK: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const X_OK: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public const F_OK: Int32 = COMPILED_CODE /* compiled code */

@Deprecated
public func open(path: std.core.String, oflag: Int32, flag: UInt32): Int32 { /* compiled code */ }

@Deprecated
public func open(path: std.core.String, oflag: Int32): Int32 { /* compiled code */ }

@Deprecated
public func creat(path: std.core.String, flag: UInt32): Int32 { /* compiled code */ }

@Deprecated
public func close(fd: Int32): Int32 { /* compiled code */ }

@Deprecated
public func lseek(fd: Int32, offset: Int64, whence: Int32): Int64 { /* compiled code */ }

@Deprecated
public func dup(fd: Int32): Int32 { /* compiled code */ }

@Deprecated
public func dup2(fd: Int32, fd2: Int32): Int32 { /* compiled code */ }

@Deprecated
public func read(fd: Int32, buffer: std.core.CPointer<UInt8>, nbyte: UIntNative): IntNative { /* compiled code */ }

@Deprecated
public func write(fd: Int32, buffer: std.core.CPointer<UInt8>, nbyte: UIntNative): IntNative { /* compiled code */ }

@Deprecated
public func isReg(path: std.core.String): Bool { /* compiled code */ }

@Deprecated
public func isDir(path: std.core.String): Bool { /* compiled code */ }

@Deprecated
public func isChr(path: std.core.String): Bool { /* compiled code */ }

@Deprecated
public func isBlk(path: std.core.String): Bool { /* compiled code */ }

@Deprecated
public func isFIFO(path: std.core.String): Bool { /* compiled code */ }

@Deprecated
public func chdir(path: std.core.String): Int32 { /* compiled code */ }

@Deprecated
public func getcwd(): std.core.String { /* compiled code */ }

@Deprecated
public func remove(path: std.core.String): Int32 { /* compiled code */ }

@Deprecated
public func rename(oldName: std.core.String, newName: std.core.String): Int32 { /* compiled code */ }

@Deprecated
public func getpid(): Int32 { /* compiled code */ }

@Deprecated
public func access(path: std.core.String, mode: Int32): Int32 { /* compiled code */ }

@Deprecated
public func umask(cmask: UInt32): UInt32 { /* compiled code */ }

@Deprecated
public func chmod(path: std.core.String, mode: UInt32): Int32 { /* compiled code */ }

@Deprecated
public func isatty(fd: Int32): Bool { /* compiled code */ }
