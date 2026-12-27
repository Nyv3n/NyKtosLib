package dev.nyven.nyktos.build;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Finds uses of JDK classes, methods and fields that an older Java release does not have.
 *
 * <p>Not reported is what the compiler itself adds for records and pattern switches, because the Java
 * Downgrader converts that.
 */
final class NewerApiFinder {

    /** Classes behind records and pattern switches. Source code rarely names them. */
    private static final Set<String> CONVERTED = Set.of(
            "java/lang/Record",
            "java/lang/MatchException",
            "java/lang/runtime/ObjectMethods",
            "java/lang/runtime/SwitchBootstraps");

    /** Their methods accept any arguments, so a call has a descriptor that is declared nowhere. */
    private static final Set<String> ANY_DESCRIPTOR = Set.of(
            "java/lang/invoke/MethodHandle",
            "java/lang/invoke/VarHandle");

    private final JdkApi jdk;
    private final Map<String, ClassInfo> ownClasses = new HashMap<>();
    private final Set<String> problems = new LinkedHashSet<>();

    // Where the reader currently is.
    private String className;
    private String sourceFile;
    private String member;
    private int line;

    private NewerApiFinder(JdkApi jdk) {
        this.jdk = jdk;
    }

    /**
     * Checks compiled classes.
     *
     * @param classFiles the contents of the class files; calls between them are resolved
     * @param jdk        the API of the release the classes must run on
     * @return one text per problem with class, method, line and the missing API; empty if there is none
     */
    static List<String> find(Collection<byte[]> classFiles, JdkApi jdk) {
        NewerApiFinder finder = new NewerApiFinder(jdk);
        for (byte[] bytes : classFiles) {
            ClassInfo info = ClassInfo.read(bytes);
            finder.ownClasses.put(info.name(), info);
        }
        for (byte[] bytes : classFiles) {
            new ClassReader(bytes).accept(finder.new UseVisitor(), 0);
        }
        return new ArrayList<>(finder.problems);
    }

    private void checkClass(String name) {
        if (JdkApi.isJdkClass(name) && !CONVERTED.contains(name) && jdk.find(name).isEmpty()) {
            report(readable(name));
        }
    }

    private void checkMember(String owner, String name, String descriptor) {
        // An array has the methods of Object, and clone() with its own return type.
        if (!owner.startsWith("[") && !resolves(owner, name, descriptor)) {
            report(readable(owner) + "." + name + (descriptor.startsWith("(") ? "()" : ""));
        }
    }

    private void checkHandle(Handle handle) {
        checkMember(handle.getOwner(), handle.getName(), handle.getDesc());
    }

    /** Searches a class and its supertypes. What cannot be looked up counts as found. */
    private boolean resolves(String owner, String name, String descriptor) {
        Deque<String> pending = new ArrayDeque<>(List.of(owner));
        Set<String> seen = new HashSet<>();
        while (!pending.isEmpty()) {
            String current = pending.poll();
            if (!seen.add(current)) {
                continue;
            }
            ClassInfo info = ownClasses.get(current);
            if (info == null) {
                info = jdk.find(current).orElse(null);
            }
            if (CONVERTED.contains(current) || ANY_DESCRIPTOR.contains(current)) {
                return true;
            }
            if (info == null) {
                // Another library, or a missing JDK class that is reported on its own.
                return true;
            }
            if (info.declares(name, descriptor)) {
                return true;
            }
            pending.addAll(info.supertypes());
            if (info.supertypes().isEmpty()) {
                pending.add("java/lang/Object");
            }
        }
        return false;
    }

    private void report(String missing) {
        String place = readable(className) + (member == null ? "" : "." + member);
        String position = sourceFile == null ? "" : " (" + sourceFile + (line > 0 ? ":" + line : "") + ")";
        problems.add(place + position + " uses " + missing);
    }

    private static String readable(String internalName) {
        return internalName.replace('/', '.').replace('$', '.');
    }

    /** Sees every class name through the remapper, and every member access through the method visitor. */
    private final class UseVisitor extends ClassRemapper {

        UseVisitor() {
            super(Opcodes.ASM9, new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                        String[] exceptions) {
                    // Without a visitor here, the remapper would not look into the method.
                    return new MethodVisitor(Opcodes.ASM9) { };
                }
            }, new Remapper(Opcodes.ASM9) {
                @Override
                public String map(String internalName) {
                    checkClass(internalName);
                    return internalName;
                }
            });
        }

        /** Remembers which class is being checked, for the problem texts. */
        @Override
        public void visit(int version, int access, String name, String signature, String superName,
                String[] interfaces) {
            NewerApiFinder.this.className = name;
            NewerApiFinder.this.sourceFile = null;
            NewerApiFinder.this.member = null;
            NewerApiFinder.this.line = 0;
            super.visit(version, access, name, signature, superName, interfaces);
        }

        /** Ignores the list of nested classes: it also names classes that only the compiler uses. */
        @Override
        public void visitInnerClass(String name, String outerName, String innerName, int access) {
            // Real uses are found where they happen.
        }

        /** Remembers the name of the source file, for the problem texts. */
        @Override
        public void visitSource(String source, String debug) {
            NewerApiFinder.this.sourceFile = source;
            super.visitSource(source, debug);
        }

        /** Checks the body of a method and remembers its name for the problem texts. */
        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                String[] exceptions) {
            member = name;
            line = 0;
            return new CallVisitor(super.visitMethod(access, name, descriptor, signature, exceptions));
        }

        /** Forgets the last method, so that it is not named for problems outside of it. */
        @Override
        public void visitEnd() {
            member = null;
            line = 0;
            super.visitEnd();
        }
    }

    private final class CallVisitor extends MethodVisitor {

        CallVisitor(MethodVisitor next) {
            super(Opcodes.ASM9, next);
        }

        /** Remembers the source line of the calls that follow. */
        @Override
        public void visitLineNumber(int number, Label start) {
            line = number;
            super.visitLineNumber(number, start);
        }

        /** Ignores debug information, which would report the same type a second time. */
        @Override
        public void visitLocalVariable(String name, String descriptor, String signature, Label start, Label end,
                int index) {
            // Not needed to run the code.
        }

        /** Reports a method call that the older release cannot resolve. */
        @Override
        public void visitMethodInsn(int opcode, String owner, String name, String descriptor,
                boolean isInterface) {
            checkMember(owner, name, descriptor);
            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        }

        /** Reports an access to a field that the older release does not have. */
        @Override
        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
            checkMember(owner, name, descriptor);
            super.visitFieldInsn(opcode, owner, name, descriptor);
        }

        /** Reports a method handle constant that the older release cannot resolve. */
        @Override
        public void visitLdcInsn(Object value) {
            if (value instanceof Handle handle) {
                checkHandle(handle);
            }
            super.visitLdcInsn(value);
        }

        /** Reports lambdas and method references whose target the older release does not have. */
        @Override
        public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrap,
                Object... arguments) {
            checkHandle(bootstrap);
            if (CONVERTED.contains(bootstrap.getOwner())) {
                // Everything else here describes the switch labels or record fields and is converted too.
                return;
            }
            for (Object argument : arguments) {
                if (argument instanceof Handle handle) {
                    checkHandle(handle);
                } else if (argument instanceof Type type && type.getSort() == Type.OBJECT) {
                    checkClass(type.getInternalName());
                }
            }
            super.visitInvokeDynamicInsn(name, descriptor, bootstrap, arguments);
        }
    }
}
