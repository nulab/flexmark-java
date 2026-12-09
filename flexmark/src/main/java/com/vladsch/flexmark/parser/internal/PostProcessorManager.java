package com.vladsch.flexmark.parser.internal;

import com.vladsch.flexmark.parser.PostProcessor;
import com.vladsch.flexmark.parser.PostProcessorFactory;
import com.vladsch.flexmark.util.ast.ClassifyingNodeTracker;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.ast.NodeClassifierVisitor;
import com.vladsch.flexmark.util.collection.OrderedSet;
import com.vladsch.flexmark.util.collection.iteration.ReversibleIterable;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.dependency.DependencyResolver;
import com.vladsch.flexmark.util.dependency.DependentItem;
import com.vladsch.flexmark.util.dependency.DependentItemMap;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;
import io.opentelemetry.instrumentation.annotations.WithSpan;

import java.util.*;

public class PostProcessorManager {
//    @SuppressWarnings("MismatchedQueryAndUpdateOfCollection")
//    final private static HashMap<DataKey<Boolean>, PostProcessorFactory> CORE_POST_PROCESSORS = new HashMap<>();
//    static {
//        //CORE_POST_PROCESSORS.put(Parser.REFERENCE_PARAGRAPH_PRE_PROCESSOR, new ReferencePreProcessorFactory());
//    }

    final private List<PostProcessorDependencyStage> postProcessorDependencies;
    final private OrderedSet<Node> allPostProcessNodes = new OrderedSet<>();

    public PostProcessorManager(List<PostProcessorDependencyStage> postProcessorDependencies) {
        this.postProcessorDependencies = postProcessorDependencies;
    }

    public static List<PostProcessorDependencyStage> calculatePostProcessors(DataHolder options, List<PostProcessorFactory> postProcessorFactories) {
        // By having the custom factories come first, extensions are able to change behavior of core syntax.
//        List<PostProcessorFactory> list = new ArrayList<>(postProcessorFactories);
//
//        // add core block preprocessors
//        for (DataKey<Boolean> processorDataKey : CORE_POST_PROCESSORS.keySet()) {
//            if (processorDataKey.get(options)) {
//                PostProcessorFactory preProcessorFactory = CORE_POST_PROCESSORS.get(processorDataKey);
//                list.add(preProcessorFactory);
//            }
//        }

        List<List<PostProcessorFactory>> resolveDependencies = DependencyResolver.resolveDependencies(postProcessorFactories, PostProcessorManager::prioritizePostProcessors, null);
        ArrayList<PostProcessorDependencyStage> dependencyStages = new ArrayList<>(resolveDependencies.size());
        for (List<PostProcessorFactory> dependencies : resolveDependencies) {
            dependencyStages.add(new PostProcessorDependencyStage(dependencies));
        }

        return dependencyStages;
    }

    @WithSpan("markdown.parse.post_process")
    public static Document processDocument(Document document, List<PostProcessorDependencyStage> processorDependencies) {
        if (!processorDependencies.isEmpty()) {
            PostProcessorManager manager = new PostProcessorManager(processorDependencies);
            document = manager.postProcess(document);
        }
        return document;
    }

    // counted instead of estimated from the text length, which in a document of a few long blocks is many times the node count
    // and would allocate large empty collections; twice the count keeps the node classification from resizing them
    private static int classifierCapacity(Document document) {
        int count = 1;
        Node node = document.getFirstChild();
        while (node != null) {
            count++;
            Node child = node.getFirstChild();
            if (child != null) {
                node = child;
                continue;
            }
            while (node != null && node.getNext() == null) {
                node = node.getParent();
                if (node == document) node = null;
            }
            if (node != null) node = node.getNext();
        }
        return count * 2 + 2;
    }

    public Document postProcess(Document document) {
        // first initialize node tracker if
        ClassifyingNodeTracker classifyingNodeTracker;

        classifyingNodeTracker = null;
        for (PostProcessorDependencyStage stage : postProcessorDependencies) {
            // idiosyncrasy of post processors the last dependency can be global, in which case it processes the whole document and no ancestry info is
            // provided
            //new ClassifyingNodeTracker()
            boolean hadGlobal = false;
            for (PostProcessorFactory dependent : stage.dependents) {
                if (dependent.affectsGlobalScope()) {
                    Span span = startPostProcessorSpan();
                    try (Scope ignored = span.makeCurrent()) {
                        PostProcessor postProcessor = dependent.apply(document);
                        span.setAttribute(POST_PROCESSOR_CLASS_ATTRIBUTE, postProcessor.getClass().getName());
                        document = postProcessor.processDocument(document);
                    } catch (Throwable t) {
                        span.setStatus(StatusCode.ERROR, t.getClass().getSimpleName() + ": " + t.getMessage());
                        throw t;
                    } finally {
                        span.end();
                    }
                    hadGlobal = true;
                    // assume it no longer reflects reality;
                    classifyingNodeTracker = null;
                } else {
                    assert !hadGlobal;

                    if (classifyingNodeTracker == null) {
                        // build the node type information by traversing the document tree
                        classifyingNodeTracker = new NodeClassifierVisitor(stage.myNodeMap, classifierCapacity(document)).classify(document);
                    }

                    Map<Class<?>, Set<Class<?>>> dependentNodeTypes = dependent.getNodeTypes();
                    Span span = startPostProcessorSpan();
                    try (Scope ignored = span.makeCurrent()) {
                        PostProcessor postProcessor = dependent.apply(document);
                        span.setAttribute(POST_PROCESSOR_CLASS_ATTRIBUTE, postProcessor.getClass().getName());
                        BitSet exclusionSet = new BitSet();
                        if (dependentNodeTypes != null) {
                            for (Set<Class<?>> excluded : dependentNodeTypes.values()) {
                                BitSet mapped = classifyingNodeTracker.getExclusionSet().indexBitSet(excluded);
                                exclusionSet.or(mapped);
                            }

                            ReversibleIterable<Node> nodes = classifyingNodeTracker.getCategoryItems(Node.class, dependentNodeTypes.keySet());
                            for (Node node : nodes) {
                                if (node.getParent() == null) continue; // was already removed
                                // now we need to get the bitset for the excluded ancestors of the node, then intersect it with the actual ancestors of this factory
                                int index;
                                BitSet nodeAncestors;
                                BitSet nodeExclusions;
                                Set<Class<?>> excluded = dependentNodeTypes.get(node.getClass());
                                if (excluded != null) {
                                    index = classifyingNodeTracker.getItems().indexOf(node);
                                    if (index != -1) {
                                        nodeAncestors = classifyingNodeTracker.getNodeAncestryMap().get(index);
                                        if (nodeAncestors != null) {
                                            nodeExclusions = classifyingNodeTracker.getExclusionSet().indexBitSet(excluded);
                                            nodeExclusions.and(nodeAncestors);
                                            if (!nodeExclusions.isEmpty()) {
                                                // has excluded ancestor
                                                continue;
                                            }
                                        }
                                    }
                                }
                                postProcessor.process(classifyingNodeTracker, node);
                            }
                        }
                    } catch (Throwable t) {
                        span.setStatus(StatusCode.ERROR, t.getClass().getSimpleName() + ": " + t.getMessage());
                        throw t;
                    } finally {
                        span.end();
                    }
                }
            }
        }

        return document;
    }

    private static final String POST_PROCESSOR_CLASS_ATTRIBUTE = "markdown.post_processor.class";

    // Started before PostProcessorFactory.apply(...) so that work done while constructing the processor
    // (which may be expensive, e.g. loading data to build matching patterns) is attributed to this span
    // instead of showing up only as unexplained time in the enclosing post_process span. The processor
    // class is therefore added as an attribute by the caller once the instance exists.
    private static Span startPostProcessorSpan() {
        // no-op span unless a Java agent (or the application) has wired GlobalOpenTelemetry
        return GlobalOpenTelemetry.getTracer("com.vladsch.flexmark")
                .spanBuilder("markdown.parse.post_processor")
                .startSpan();
    }

    static DependentItemMap<PostProcessorFactory> prioritizePostProcessors(DependentItemMap<PostProcessorFactory> dependentMap) {
        // put globals last
        List<DependentItemMap.Entry<Class<?>, DependentItem<PostProcessorFactory>>> prioritized = dependentMap.entries();
        prioritized.sort((e1, e2) -> {
            int g1 = e1.getValue().isGlobalScope ? 1 : 0;
            int g2 = e2.getValue().isGlobalScope ? 1 : 0;
            return g1 - g2;
        });

        BitSet dependentMapSet = dependentMap.keySet().keyDifferenceBitSet(prioritized);
        if (dependentMapSet.isEmpty()) {
            return dependentMap;
        }

        DependentItemMap<PostProcessorFactory> prioritizedMap = new DependentItemMap<>(prioritized.size());
        prioritizedMap.addAll(prioritized);

        return prioritizedMap;
    }

    public static class PostProcessorDependencyStage {
        final Map<Class<? extends Node>, Set<Class<?>>> myNodeMap;
        final List<PostProcessorFactory> dependents;

        public PostProcessorDependencyStage(List<PostProcessorFactory> dependents) {
            // compute mappings
            HashMap<Class<? extends Node>, Set<Class<?>>> nodeMap = new HashMap<>();

            for (PostProcessorFactory dependent : dependents) {
                Map<Class<?>, Set<Class<?>>> types = dependent.getNodeTypes();
                if ((types == null || types.isEmpty()) && !dependent.affectsGlobalScope()) {
                    throw new IllegalStateException("PostProcessorFactory " + dependent + " is not document post processor and has empty node map, does nothing, should not be registered.");
                }

                if (types != null) {
                    for (Map.Entry<Class<?>, Set<Class<?>>> entry : types.entrySet()) {
                        if (Node.class.isAssignableFrom(entry.getKey())) {
                            Set<Class<?>> classes = nodeMap.get(entry.getKey());
                            Set<Class<?>> value = entry.getValue();
                            if (classes == null) {
                                // copy so it is not modified by additional dependencies injecting other exclusions by mistake
                                classes = new HashSet<>(value);
                                //noinspection unchecked
                                nodeMap.put((Class<? extends Node>) entry.getKey(), classes);
                            } else {
                                try {
                                    classes.addAll(value);
                                } catch (UnsupportedOperationException e) {
                                    classes = new HashSet<>(classes);
                                    classes.addAll(value);
                                }
                            }
                        }
                    }
                }
            }

            this.dependents = dependents;
            this.myNodeMap = nodeMap;
        }
    }
}
