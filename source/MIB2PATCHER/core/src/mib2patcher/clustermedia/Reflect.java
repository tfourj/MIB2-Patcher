/*
 * Ported from the reflection helpers in MediaText.java of mib-cluster-map
 * (https://github.com/MacsInSpace/mib-cluster-map).
 *
 * Copyright (c) 2026 MacsInSpace and contributors
 * Copyright (c) 2026 TfourJ
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version. See LICENSE.
 */
package mib2patcher.clustermedia;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Reflection on the stock cockpit widgets, whose fields and most methods are
 * not public. New class, not part of lsd.jxe. Each lookup walks up the class
 * chain, as the field or method is declared in a superclass.
 */
final class Reflect {

    static final Class[] NONE = new Class[0];
    static final Object[] NO_ARGS = new Object[0];

    private Reflect() {
    }

    static Object call(Object target, String name) throws Exception {
        return call(target, name, NONE, NO_ARGS);
    }

    static Object call(Object target, String name, Class[] types, Object[] args) throws Exception {
        Method method = method(target.getClass(), name, types);
        if (method == null) {
            throw new NoSuchMethodException(name);
        }
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getTargetException();
            throw cause instanceof Exception ? (Exception) cause : e;
        }
    }

    static void callInt(Object target, String name, int value) throws Exception {
        call(target, name, new Class[] {Integer.TYPE}, new Object[] {new Integer(value)});
    }

    static Method method(Class c, String name, Class[] types) {
        for (; c != null; c = c.getSuperclass()) {
            try {
                Method method = c.getDeclaredMethod(name, types);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException e) {
                // Declared in a superclass
            }
        }
        return null;
    }

    static Object get(Object target, String name) throws Exception {
        for (Class c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                // Declared in a superclass
            }
        }
        throw new NoSuchFieldException(name);
    }

    static int getInt(Object target, String name) throws Exception {
        Object value = get(target, name);
        return value instanceof Integer ? ((Integer) value).intValue() : Integer.MIN_VALUE;
    }

    /** True if o is an instance of exactly this class. */
    static boolean is(Object o, String className) {
        return o != null && o.getClass().getName().equals(className);
    }
}
