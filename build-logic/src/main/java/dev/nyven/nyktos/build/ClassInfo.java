package dev.nyven.nyktos.build;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * The parts of a compiled class that decide whether a call to it can be resolved.
 *
 * @param name       the internal name, for example {@code java/util/List}
 * @param supertypes the internal names of the superclass and the interfaces
 * @param members    the declared methods and fields, each as name plus descriptor
 */
record ClassInfo(String name, List<String> supertypes, Set<String> members) {

    /**
     * Reads the supertypes and members of a class.
     *
     * @param bytes the content of the class file
     * @return what the class declares
     */
    static ClassInfo read(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        List<String> supertypes = new ArrayList<>(List.of(reader.getInterfaces()));
        if (reader.getSuperName() != null) {
            supertypes.add(reader.getSuperName());
        }

        Set<String> members = new HashSet<>();
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                    String[] exceptions) {
                members.add(name + descriptor);
                return null;
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature,
                    Object value) {
                members.add(name + descriptor);
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return new ClassInfo(reader.getClassName(), supertypes, members);
    }

    /**
     * Tells whether the class itself declares a member.
     *
     * @param memberName the name of the method or field
     * @param descriptor its descriptor
     * @return whether it is declared here
     */
    boolean declares(String memberName, String descriptor) {
        return members.contains(memberName + descriptor);
    }
}
