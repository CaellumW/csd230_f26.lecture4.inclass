package csd230.lab1.controllers;

public class GelPolishNotFoundException extends RuntimeException{
    public GelPolishNotFoundException(Long id) {
        super("Gel polish not found with id: " + id);
    }
}
