package hcp.ds;

import java.util.*;

/**
 * Hand-written hash table (separate chaining + automatic resizing).
 * Used as the in-memory index for bookings, slot usage and the package cache,
 * so every lookup is O(1) on average instead of a database/array scan.
 * Null keys and null values are not allowed.
 */
public class HashTable<K, V> {
    private static final class Node<K, V> {
        final K key; V value; Node<K, V> next;
        Node(K k, V v, Node<K, V> n) { key = k; value = v; next = n; }
    }

    private Node<K, V>[] buckets;
    private int size, collisions;

    public HashTable() { buckets = newArray(16); }

    @SuppressWarnings("unchecked")
    private Node<K, V>[] newArray(int n) { return (Node<K, V>[]) new Node[n]; }

    /** Hash function: spread the high bits, make non-negative, fold into table size. */
    private static int indexFor(Object key, int n) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        return (h & 0x7fffffff) % n;
    }

    public synchronized V put(K key, V value) {
        int i = indexFor(key, buckets.length);
        for (Node<K, V> n = buckets[i]; n != null; n = n.next)
            if (n.key.equals(key)) { V old = n.value; n.value = value; return old; }
        if (buckets[i] != null) collisions++;
        buckets[i] = new Node<>(key, value, buckets[i]);
        size++;
        if (size > buckets.length * 0.75) resize();
        return null;
    }

    public synchronized V get(K key) {
        for (Node<K, V> n = buckets[indexFor(key, buckets.length)]; n != null; n = n.next)
            if (n.key.equals(key)) return n.value;
        return null;
    }

    public synchronized boolean containsKey(K key) { return get(key) != null; }

    public synchronized V remove(K key) {
        int i = indexFor(key, buckets.length);
        Node<K, V> prev = null;
        for (Node<K, V> n = buckets[i]; n != null; prev = n, n = n.next) {
            if (n.key.equals(key)) {
                if (prev == null) buckets[i] = n.next; else prev.next = n.next;
                size--;
                return n.value;
            }
        }
        return null;
    }

    private void resize() {
        Node<K, V>[] old = buckets;
        buckets = newArray(old.length * 2);
        collisions = 0;
        for (Node<K, V> head : old)
            for (Node<K, V> n = head; n != null; n = n.next) {
                int i = indexFor(n.key, buckets.length);
                if (buckets[i] != null) collisions++;
                buckets[i] = new Node<>(n.key, n.value, buckets[i]);
            }
    }

    public synchronized List<V> values() {
        List<V> out = new ArrayList<>();
        for (Node<K, V> head : buckets) for (Node<K, V> n = head; n != null; n = n.next) out.add(n.value);
        return out;
    }

    public synchronized int size() { return size; }

    public synchronized Map<String, Object> stats() {
        int longest = 0;
        for (Node<K, V> head : buckets) {
            int len = 0;
            for (Node<K, V> n = head; n != null; n = n.next) len++;
            longest = Math.max(longest, len);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("buckets", buckets.length);
        m.put("entries", size);
        m.put("loadFactor", Math.round(100.0 * size / buckets.length) / 100.0);
        m.put("collisions", collisions);
        m.put("longestChain", longest);
        return m;
    }
}
