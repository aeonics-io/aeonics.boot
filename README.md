<h1 align="center">
  <a href="https://aeonics.io"><img src="./.github/img/logo.png" alt="Aeonics"></a>
</h1>

## Introduction

Aeonics introduces a Java-based, cloud-native framework designed for scalable 
cell-based architectures. It offers a lightweight, fast, and adaptable runtime 
environment suited for both edge devices and massive cloud infrastructures.

The system is composed of the `Nucleus Runtime` which is the core of the system.
Everything else takes the form of plugins to bring additional functionalities 
to the system.

Some advanced plugins are branded under the name `Bloodstream Enterprise Suite`.

## Objective

The objective of the Nucleus Runtime is to provide a dynamic, secure, modular, 
and efficient runtime solution that supports real-time modifications and robust 
security measures. It aims to facilitate seamless and scalable deployments 
across diverse environments whilst keeping the footprint of the system minimal.

## Principles

Aeonics is built on the principles of lightness, adaptability, and security. 
It emphasizes a zero-dependency architecture for enhanced security, supports 
asynchronous operations for better load management, and encourages no-code, 
reusable functions for business agility.

This repository defines the global behavior of the system and the base 
principles that plugins shall follow. It is the boot loader of the application 
but does not provide an implementation.

## Getting Started

### Prerequisites

Aeonics requires Java 11+. That's about it.

### 1. Compile and package

You can use your favourite tool (Maven, Gradle,...) but to be honest, we prefer
the plain simple standard and out-of-the-box `javac`.

```shell
javac -source 11 -target 11 -nowarn -XDignore.symbol.file \
      -d aeonics.system/bin \
      --module-source-path . \
      --module aeonics.system

jar -c --file=ae.jar \
    --main-class=aeonics.Boot \
    -C aeonics.system/bin/aeonics.system \
    .
```

### 2. Run

You can use any CI/CD tool to package, bundle and deploy the system although
nothing is yet as effective as the plain old `java` command.

```shell
java -DSYSTEM_PLUGIN_PATH=plugins \
     -DMANAGER_LOGGER_LEVEL=800 \
     --module-path ae.jar \
     --module aeonics.system/aeonics.Boot
```

## Contributing

Contributions are welcome and governed by the internal project guidelines,
security practices and eco-design considerations. You may submit ideas or 
pull requests and we will review it carefully.
